package com.acerting.jibwing;

import android.content.Context;
import android.net.Network;
import android.os.SystemClock;
import java.net.Proxy;
import java.net.URI;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import okhttp3.*;
import okio.ByteString;
import org.json.JSONObject;

/** Authenticated semantic camera commands and PCM; no cloud API key ever reaches the phone. */
final class Gateway implements PhoneAudio.Sender {
    // A suggestion picture as base64 text: the server sends at most 1.5 MB of JPEG.
    static final int MAX_SUGGESTION_BASE64=2097152;
    private final UploadBacklog backlog=new UploadBacklog(line->android.util.Log.i("Jibwing",line));
    private final Context context;private final Consumer<String> log;private final Runnable finished,changed;
    private final String url,token,address;private final boolean cellular,usb;
    private final ExecutorService startup=Executors.newSingleThreadExecutor(),io=Executors.newFixedThreadPool(2);
    // Releases and opens of the phone audio route, one at a time and in order.
    private final ExecutorService audioWork=Executors.newSingleThreadExecutor();
    // The on-screen stick, in order: its last 0, 0 must come after every rate before it.
    private final ExecutorService stick=Executors.newSingleThreadExecutor();
    private final ThreadPoolExecutor actions=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(2));
    private final ThreadPoolExecutor phonePictures=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(1));
    private final PhoneVision phoneVision;
    private final ScheduledExecutorService monitor=Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean closing=new AtomicBoolean();
    private final CompletableFuture<Void> protocolReady=new CompletableFuture<>();
    private final ServerClock serverClock=new ServerClock();
    private Networks networks;private PocketBluetooth bluetooth;private CameraConnection camera;
    private OkHttpClient client;private volatile WebSocket socket;
    private final VoiceAudio<PhoneAudio> audio=new VoiceAudio<>();
    // Only the serialized camera actions use these; the audio route is checked live at both ends.
    private PhoneAudio selectionVoice;
    private List<Object> selectionRoute;
    private String objectView="";
    private volatile boolean commandsRequireHeadset=true;
    private volatile boolean ready,talking,voiceUsed,vision,pocketCoaching,protocolConfirmed;private volatile long lastServer;
    private volatile byte[] preview;
    private volatile boolean showPreview=true;
    // The AI's latest suggestion picture, in memory only, until closed or replaced; never saved.
    private volatile byte[] suggestion;
    private volatile String pendingControl;
    // What the screen shows; the server owns the conversation itself.
    private volatile JSONObject cameraState;private volatile long cameraLateSince;
    private volatile Boolean reportedRecording;
    private volatile String voicePhase="off",companionName="",brainId="";
    private volatile double maxMinutes;
    private volatile List<Brain> brains=List.of();
    private final AiPreferences ai;
    // Custom instructions sent for a check, by request id; "start" holds the ones the last conversation started with.
    private final Map<String,AiPreferences.Review> customChecks=new ConcurrentHashMap<>();
    private int customCheck;
    /** A voice the server offers: a live voice (Gemini Live, OpenAI Live), or an ElevenLabs agent whose model has a
     *  provider (vendor: Claude, GPT…) and a name among its models (choice: Opus 5.5). */
    static final class Brain {
        final String id,family,vendor,choice,label,detail;final boolean vision,proactiveVideo;
        Brain(JSONObject brain) throws org.json.JSONException {
            this(brain.getString("id"),brain.getString("family"),brain.getString("vendor"),brain.getString("choice"),
                brain.getString("label"),brain.getString("detail"),brain.getBoolean("vision"),brain.getBoolean("proactive_video"));
        }
        Brain(String id,String family,String vendor,String choice,String label,String detail,boolean vision,boolean proactiveVideo) {
            this.id=id;this.family=family;this.vendor=vendor;this.choice=choice;this.label=label;this.detail=detail;this.vision=vision;
            this.proactiveVideo=proactiveVideo;
        }
    }
    boolean ready(){return ready;}boolean talking(){return talking;}byte[] preview(){return preview;}
    synchronized void showPreview(boolean visible){showPreview=visible;if(!visible)preview=null;}
    byte[] suggestion(){return suggestion;}
    void dismissSuggestion(){suggestion=null;}
    private synchronized void publishPreview(byte[] image){preview=showPreview?image:null;}
    boolean controlsReady(){return ready&&pendingControl==null;}
    boolean canRecord(){return !usb;}
    boolean usb(){return usb;}
    JSONObject cameraState(){return cameraState;}
    boolean cameraLate(){return cameraLateSince!=0;}
    String voicePhase(){return voicePhase;}
    String companionName(){return companionName;}
    String brainId(){return brainId;}
    /** Whether the current voice may send Pocket pictures: what was chosen, or what the model changed by voice. */
    boolean vision(){return vision;}
    boolean pocketCoaching(){return pocketCoaching;}
    List<Brain> brains(){return brains;}
    double maxMinutes(){return maxMinutes;}

    Gateway(Context context,String url,String token,String address,boolean cellular,boolean usb,boolean phoneCameras,Consumer<String> log,Runnable changed,Runnable finished) {
        this.context=context;this.url=url;this.token=token;this.address=address;this.cellular=cellular;this.usb=usb;this.log=log;this.changed=changed;this.finished=finished;
        URI uri=URI.create(url);
        if(!"wss".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null||!"/session".equals(uri.getPath()))
            throw new IllegalArgumentException("Use a trusted wss://server:port/session URL");
        if(token.length()<32||token.length()>128)throw new IllegalArgumentException("Invalid pairing token");
        phoneVision=new PhoneVision(context,phoneCameras);ai=new AiPreferences(context);
    }
    void start(){startup.execute(()->{try{open();}catch(Exception error){fail(error);}});}
    private void open() throws Exception {
        log.accept(string(R.string.preparing_internet));networks=new Networks(context);Network uplink=networks.internet(cellular,!usb);
        if(closing.get())return;
        log.accept(string(R.string.checking_protocol));
        client=new OkHttpClient.Builder().socketFactory(uplink.getSocketFactory())
            .dns(host->Arrays.asList(uplink.getAllByName(host))).proxy(Proxy.NO_PROXY)
            .retryOnConnectionFailure(false).connectTimeout(10,TimeUnit.SECONDS).readTimeout(0,TimeUnit.SECONDS).pingInterval(10,TimeUnit.SECONDS).build();
        lastServer=SystemClock.elapsedRealtime();
        socket=client.newWebSocket(new Request.Builder().url(url).build(),new WebSocketListener(){
            @Override public void onOpen(WebSocket ws,Response response) {
                socket=ws;
                if(closing.get()){ws.cancel();return;}
                try{json(new JSONObject().put("type","auth").put("version",BuildConfig.PROTOCOL_VERSION).put("role","gateway").put("token",token)
                    .put("camera",new JSONObject().put("transport",usb?"usb":"wifi").put("can_record",!usb).put("can_track",!usb).put("can_settings",!usb)));}
                catch(Exception error){fail(error);}
            }
            @Override public void onMessage(WebSocket ws,String text){try{lastServer=SystemClock.elapsedRealtime();message(new JSONObject(text));}catch(Exception error){fail(error);}}
            @Override public void onMessage(WebSocket ws,ByteString bytes){
                try {
                    lastServer=SystemClock.elapsedRealtime();PhoneAudio current=audio.current();
                    if(current!=null) {
                        // A malformed packet is a protocol error; a phone speaker that cannot keep up ends the voice.
                        try{current.enqueue(bytes.toByteArray());}catch(IllegalStateException overflow){endVoice(overflow);}
                    }
                    // Speech still in flight when a voice ends is dropped; speech before any voice is a protocol error.
                    else if(!voiceUsed)throw new IllegalStateException("Unexpected speaker audio");
                }catch(Exception error){fail(error);}
            }
            @Override public void onFailure(WebSocket ws,Throwable error,Response response){fail(new IllegalStateException(string(R.string.server_connection_failed,safe(error.getMessage())),error));}
            @Override public void onClosed(WebSocket ws,int code,String reason){if(!closing.get())close(string(R.string.server_disconnected,reason));}
            @Override public void onClosing(WebSocket ws,int code,String reason){ws.close(code,reason);if(!closing.get())close(string(R.string.server_closed,reason));}
        });
        try{protocolReady.get(15,TimeUnit.SECONDS);}
        catch(TimeoutException timeout){throw new IllegalStateException(string(R.string.protocol_timeout),timeout);}
        if(closing.get())return;
        if(usb) {
            PocketUsb connected=new PocketUsb();camera=connected;connected.open(context);
        } else {
            bluetooth=new PocketBluetooth(context,log);bluetooth.open(address);
            Network wifi=networks.camera(bluetooth.ssid(),bluetooth.password());
            if(closing.get())return;
            PocketLink connected=new PocketLink();camera=connected;connected.open(wifi);bluetooth.check();
        }
        networks.check();
        if(closing.get())return;
        log.accept(string(R.string.preview_ready));
        lastServer=SystemClock.elapsedRealtime();
        json(new JSONObject().put("type","camera_ready").put("version",BuildConfig.PROTOCOL_VERSION));
        monitor.scheduleWithFixedDelay(()->{
            try {
                if(closing.get())return;if(bluetooth!=null)bluetooth.check();networks.check();
                try{
                    camera.status();
                    // Freshness and telemetry stay active; hidden Wi-Fi previews need no JPEG compression.
                    if(showPreview)publishPreview(usb?((PocketUsb)camera).preview():((PocketLink)camera).preview());
                }
                catch(Exception error){throw usb&&!closing.get()?UsbDrops.dropped(context,error):error;}
                // The server reports every second, even while the camera state is late; cellular stalls last seconds.
                long limit=ready?10000:15000;
                if(SystemClock.elapsedRealtime()-lastServer>limit)throw new IllegalStateException("Server heartbeat stopped; closing this session's recording");
            }catch(Exception error){fail(error);}
        },1,1,TimeUnit.SECONDS);
    }
    private void message(JSONObject message) throws Exception {
        String type=message.getString("type");
        if(type.equals("protocol")){
            if(protocolConfirmed)throw new IllegalStateException("Duplicate protocol confirmation");
            Handshake.require(message.opt("version"));protocolConfirmed=true;protocolReady.complete(null);return;
        }
        if(!protocolConfirmed&&!type.equals("error"))throw new IllegalStateException(string(R.string.protocol_unconfirmed));
        switch(type) {
            case "camera_request": {
                serverClock.observe(message.getLong("sent_ms"),SystemClock.elapsedRealtime());
                String command=message.getString("command");
                long receivedAt=SystemClock.elapsedRealtime();
                long imageGeneration=phoneVision.generation();
                Runnable operation=()->reply(message,receivedAt,imageGeneration);
                JSONObject arguments=message.optJSONObject("arguments");
                boolean readSelfie=command.equals("selfie_tracking")&&arguments!=null&&arguments.length()==0;
                try{if(Set.of("audio_input_mode","voice_route","voice_say").contains(command))audioWork.execute(operation);
                    else if(command.equals("vision_capture"))phonePictures.execute(operation);
                    else if(readSelfie||Set.of("stop","track_stop","status","tracking_status","picture","vision_sources","voice_status","audio_input","suggestion_show").contains(command))io.execute(operation);else actions.execute(operation);}
                catch(RejectedExecutionException busy) {
                    if(closing.get())break;
                    json(new JSONObject().put("type","camera_response").put("id",message.optString("id")).put("ok",false)
                        .put("error","The Pocket is busy with earlier commands"));
                }
                break;
            }
            case "ready": {
                Handshake.require(message.opt("version"));
                org.json.JSONArray list=message.getJSONArray("brains");List<Brain> offered=Brains.parse(list);
                if(offered.isEmpty())throw new IllegalStateException("The server offers no voice brain");
                // Kept for the next time the screen shows its brains before connecting.
                Brains.save(context,url,list);
                brains=offered;maxMinutes=message.optDouble("max_minutes",0);ready=true;
                log.accept(string(R.string.camera_connected));
                // Saved while offline: the server checks them now, not when a conversation is about to start.
                checkCustomInstructions();
                break;
            }
            case "audio_config": {
                if(audio.current()!=null||!talking)throw new IllegalStateException("Unexpected voice configuration");
                // End conversation was pressed while the server prepared: its voice_stop ends this voice.
                if("ending".equals(voicePhase))break;
                // Failing to open the phone's audio (headset gone, focus refused) ends only the voice.
                try {
                    // The previous voice may still be releasing the audio route this one is about to take.
                    audioWork.submit(()->{}).get(5,TimeUnit.SECONDS);
                    audio.open(()->new PhoneAudio(context,message.getInt("input_rate"),message.getInt("output_rate"),
                            AudioDevices.selected(context,true),AudioDevices.selected(context,false),this,this::endVoice),
                        opened->{try{json(new JSONObject().put("type","audio_ready").put("state",new JSONObject(opened.routeStatus())));}
                            catch(org.json.JSONException error){throw new IllegalStateException(error);}opened.start();changed.run();});
                }catch(TimeoutException stuck){endVoice(new IllegalStateException("The previous conversation's audio is still closing"));}
                catch(Exception error){endVoice(error);}
                break;
            }
            case "listening":companionName=message.getString("name");voicePhase="listening";log.accept(string(R.string.listening_for,companionName));break;
            case "talking":companionName=message.getString("name");voicePhase="talking";log.accept(string(R.string.conversation_open));break;
            case "conversation_ended":phoneVision.cancel();voicePhase="listening";log.accept(string(R.string.conversation_finished));break;
            case "voice_ended": {
                // Only the voice ended: the camera, its picture and any recording carry on.
                synchronized(audio){releaseAudio();talking=false;voicePhase="off";}
                phoneVision.cancel();
                log.accept(string(R.string.voice_ended,message.getString("reason")));break;
            }
            case "vision": {
                // The model changed image sharing on a spoken request; the screen shows what it now is.
                String mode=message.getString("vision");
                if(!mode.equals("off")&&!mode.equals("on-demand"))throw new IllegalArgumentException("Unknown vision setting");
                vision=mode.equals("on-demand");
                if(!vision)phoneVision.cancel();
                log.accept(string(vision?R.string.vision_now_on:R.string.vision_now_off));break;
            }
            case "clear": {
                PhoneAudio current=audio.current();
                // The track can be closing for a voice that just ended; that ends only the voice.
                if(current!=null)try{current.clear((int)message.getLong("epoch"));}catch(IllegalStateException closing){endVoice(closing);}
                break;
            }
            case "camera_status":cameraState=message.getJSONObject("state");cameraLateSince=0;changed.run();break;
            case "camera_late":if(cameraLateSince==0)cameraLateSince=SystemClock.elapsedRealtime();changed.run();break;
            case "control_result": {
                if(message.getString("id").equals(pendingControl))pendingControl=null;
                // A refused or failed command is news for the person, not a reason to drop the camera.
                if(!message.getBoolean("ok")){log.accept(string(R.string.command_failed,message.optString("error",string(R.string.unknown_error))));break;}
                JSONObject result=message.optJSONObject("result");
                if(result!=null&&result.has("jpeg")){if(showPreview)publishPreview(android.util.Base64.decode(result.getString("jpeg"),android.util.Base64.DEFAULT));log.accept(string(R.string.view_refreshed));}
                else log.accept(string(R.string.command_confirmed));
                break;
            }
            case "custom_instructions_review": {
                AiPreferences.Review check=customChecks.remove(message.getString("id"));
                if(check==null)throw new IllegalStateException("Unexpected custom instructions review");
                if(!message.getBoolean("ok")) {
                    String error=message.getString("error");
                    if(ai.failed(check,error))log.accept(string(R.string.custom_check_failed,error));
                }
                else {
                    boolean accepted=message.getBoolean("accepted");String reason=message.getString("reason");
                    if(ai.verdict(check,accepted,reason))
                        log.accept(accepted?string(R.string.custom_ready):string(R.string.custom_not_accepted,reason));
                }
                changed.run();break;
            }
            case "error":throw new IllegalStateException(message.getString("message"));
            default:throw new IllegalArgumentException("Unknown server message");
        }
    }
    /** {@code serverNowMs} is the server's clock now (ServerClock), which deadline_ms counts on. */
    static void validateRequest(JSONObject request,long serverNowMs) throws Exception {
        String id=request.getString("id"),command=request.getString("command");
        if(id.length()>64||!Set.of("status","settings","set_setting","picture","vision_sources","vision_capture","zoom","move","stop","start_recording","stop_recording","voice_route","voice_status","command_audio","voice_say","audio_input","audio_input_mode","aim","tracking_view","tracking_status","tracking_observation","track_start","track_stop","selfie_tracking","suggestion_show").contains(command))throw new IllegalArgumentException("Invalid camera request");
        long remaining=request.getLong("deadline_ms")-serverNowMs;
        if(remaining<=0)throw new IllegalStateException("Camera command expired before the phone could run it");
        if(remaining>5000)throw new IllegalArgumentException("Camera command deadline is too far ahead");
        JSONObject args=request.getJSONObject("arguments");
        if(command.equals("vision_capture")) {
            if(args.length()!=2||!(args.opt("source") instanceof String)||!(args.opt("zoom") instanceof Number))
                throw new IllegalArgumentException("A phone picture needs source and zoom");
            PhoneVision.source(args.getString("source"));
            if(!Double.isFinite(args.getDouble("zoom"))||args.getDouble("zoom")<=0)throw new IllegalArgumentException("Phone zoom must be a positive finite number");
        }
        else if(command.equals("set_setting")) {
            if(args.length()!=3||!args.has("voice_guard")||!(args.opt("setting") instanceof String)||!(args.opt("value") instanceof String))
                throw new IllegalArgumentException("Changing a camera setting takes setting and value strings");
            CameraSettings.command(args.getString("setting"),args.getString("value"));
            readVoiceGuard(args);
        }
        else if(command.equals("zoom")) {
            if(args.length()>1||(args.length()==1&&!(args.opt("factor") instanceof Number)))throw new IllegalArgumentException("Zoom takes an optional factor");
            if(args.has("factor"))Zoom.factor(args.getDouble("factor"));
        }
        else if(command.equals("track_stop")) {
            Object target=args.opt("target_id");
            if(args.length()>1||(args.length()==1&&(!(target instanceof Integer)||(Integer)target<1||(Integer)target>65535)))
                throw new IllegalArgumentException("Stopping a selection takes an optional target_id integer within 1..65535");
        }
        else if(command.equals("selfie_tracking")) {
            if(args.length()>1||(args.length()==1&&!(args.opt("enabled") instanceof Boolean)))throw new IllegalArgumentException("Selfie tracking takes an optional enabled boolean");
        }
        else if(command.equals("tracking_view")) {
            if(args.length()!=1||!(args.opt("object_target") instanceof Boolean))
                throw new IllegalArgumentException("A tracking view needs an object_target boolean");
        }
        else if(command.equals("track_start")) {
            if(args.length()!=4||!args.has("voice_guard")||!(args.get("view_id") instanceof String)||args.getString("view_id").length()!=32
                ||!(args.opt("object_target") instanceof Boolean))
                throw new IllegalArgumentException("Tracking needs the view_id, box, and object_target flag of a new tracking view");
            Tracking.box(trackingBox(args));
            if(args.getBoolean("object_target")!=(readVoiceGuard(args)!=null))
                throw new IllegalArgumentException("Object tracking requires its voice command guard");
        }
        else if(command.equals("aim")) {
            if(args.length()!=2||!args.has("pan_degrees")||!args.has("tilt_degrees"))throw new IllegalArgumentException("Aim takes pan_degrees and tilt_degrees");
            // A null tilt turns the pan alone, keeping the tilt wherever it is.
            boolean panOnly=args.isNull("tilt_degrees");
            for(String key:panOnly?new String[]{"pan_degrees"}:new String[]{"pan_degrees","tilt_degrees"})if(!(args.get(key) instanceof Number)||!Double.isFinite(args.getDouble(key)))
                throw new IllegalArgumentException("Aim angles must be numbers");
            if(Math.abs(args.getDouble("pan_degrees"))>360||!panOnly&&Math.abs(args.getDouble("tilt_degrees"))>90)throw new IllegalArgumentException("Aim is outside its limits");
        }
        else if(command.equals("audio_input_mode")) {
            if(args.length()!=1||!(args.opt("measurement") instanceof Boolean))throw new IllegalArgumentException("Audio input mode needs a measurement boolean");
        }
        else if(command.equals("voice_route")) {
            if(args.length()<1||args.length()>2)throw new IllegalArgumentException("Select an input, an output, or both");
            java.util.Iterator<String> keys=args.keys();
            while(keys.hasNext()){String key=keys.next();
                if(!Set.of("input","output").contains(key)||!args.getString(key).matches(key+"-[0-9a-f]{16}"))throw new IllegalArgumentException("Invalid audio device key");
            }
        }
        else if(command.equals("voice_say")) {
            if(args.length()!=4||!args.getString("output").matches("output-[0-9a-f]{16}")
                ||!args.getString("session").matches("[0-9a-f-]{36}")||!(args.opt("epoch") instanceof Number)
                ||args.getLong("epoch")<0||args.getLong("epoch")>0xffffffffL||args.getString("pcm").length()>3840000)
                throw new IllegalArgumentException("Invalid routed speech request");
        }
        else if(command.equals("suggestion_show")) {
            if(args.length()!=1||!(args.opt("jpeg") instanceof String)||args.getString("jpeg").isEmpty()||args.getString("jpeg").length()>MAX_SUGGESTION_BASE64)
                throw new IllegalArgumentException("A suggestion needs one JPEG picture");
        }
        else if(!command.equals("move")&&args.length()!=0)throw new IllegalArgumentException("Unexpected camera arguments");
        if(command.equals("move")) {
            java.util.Iterator<String> keys=args.keys();
            while(keys.hasNext())if(!Set.of("direction","seconds","speed").contains(keys.next()))throw new IllegalArgumentException("Unexpected movement argument");
            if(!Set.of("left","right","up","down").contains(args.getString("direction")))throw new IllegalArgumentException("Invalid movement direction");
            for(String key:new String[]{"seconds","speed"})if(args.has(key)&&!(args.get(key) instanceof Number))throw new IllegalArgumentException("Movement values must be numbers");
            double seconds=args.optDouble("seconds",.4),speed=args.optDouble("speed",.15);
            if(!Double.isFinite(seconds)||seconds<.05||seconds>2||!Double.isFinite(speed)||speed<.05||speed>.4)throw new IllegalArgumentException("Movement is outside its limits");
        }
    }
    private static java.util.List<Object> trackingBox(JSONObject args) throws Exception {
        org.json.JSONArray values=args.getJSONArray("box");java.util.List<Object> result=new java.util.ArrayList<>();
        for(int i=0;i<values.length();i++)result.add(values.get(i));return result;
    }
    private Map<String,Object> requireCommandAudio(PhoneAudio expected) {
        if(expected==null||audio.current()!=expected)
            throw new IllegalStateException("The voice conversation changed; start a new object selection");
        return expected.commandAudio(commandsRequireHeadset);
    }
    private static VoiceCommandGuard readVoiceGuard(JSONObject args) throws Exception {
        if(args.isNull("voice_guard"))return null;
        JSONObject value=args.getJSONObject("voice_guard");
        if(value.length()!=2)throw new IllegalArgumentException("A voice command needs its confirmed audio route and phone-clock expiry");
        org.json.JSONArray route=value.getJSONArray("audio");List<Object> items=new java.util.ArrayList<>();
        for(int i=0;i<route.length();i++)items.add(route.get(i));
        return new VoiceCommandGuard(items,value.get("expires_ns"));
    }
    private Runnable commandGuard(JSONObject args,PhoneAudio current) throws Exception {
        VoiceCommandGuard guard=readVoiceGuard(args);
        return guard==null?null:()->guard.require(requireCommandAudio(current),SystemClock.elapsedRealtimeNanos());
    }
    private Map<String,Object> trackingView(boolean object) throws Exception {
        selectionVoice=null;selectionRoute=null;objectView="";
        NativeTracking tracker=(NativeTracking)camera;
        if(!object)return tracker.trackingView();
        PhoneAudio current=audio.current();List<Object> route=VoiceCommandGuard.identity(requireCommandAudio(current));
        // A new object request replaces earlier tracking without another model/tool round trip.
        tracker.stopTracking(null);
        Map<String,Object> result=tracker.trackingView();
        Map<String,Object> state=requireCommandAudio(current);
        if(!route.equals(VoiceCommandGuard.identity(state)))
            throw new IllegalStateException("The audio route changed while taking the picture; request a new view");
        selectionVoice=current;selectionRoute=route;objectView=(String)result.get("view_id");
        Map<String,Object> reply=new java.util.HashMap<>(result);reply.put("audio",state);return reply;
    }
    private Map<String,Object> startTracking(JSONObject args) throws Exception {
        boolean object=args.getBoolean("object_target");
        PhoneAudio current=selectionVoice;List<Object> route=selectionRoute;String view=objectView;
        selectionVoice=null;selectionRoute=null;objectView="";
        if(object&&(!args.getString("view_id").equals(view)||route==null||!route.equals(VoiceCommandGuard.identity(requireCommandAudio(current)))))
            throw new IllegalStateException("Object tracking needs a new view from this conversation's current audio route");
        NativeTracking tracker=(NativeTracking)camera;
        Map<String,Object> result=tracker.startTracking(args.getString("view_id"),trackingBox(args),commandGuard(args,current));
        if(object)try {
            if(!route.equals(VoiceCommandGuard.identity(requireCommandAudio(current))))throw new IllegalStateException("The audio route changed during selection");
        }catch(Exception error) {
            try{tracker.stopTracking(((Number)result.get("target_id")).intValue());}
            catch(Exception cleanup){throw new IllegalStateException("The audio route changed and tracking could not be stopped; stop it on the Pocket",cleanup);}
            throw error;
        }
        return result;
    }
    private void reply(JSONObject request,long receivedAt,long imageGeneration) {
        try {
            JSONObject response=new JSONObject().put("type","camera_response").put("id",request.optString("id"));
            try {
                validateRequest(request,serverClock.now(SystemClock.elapsedRealtime()));
                if(closing.get())throw new IllegalStateException("Companion is closing");
                JSONObject args=request.getJSONObject("arguments");Map<String,Object> result;
                String command=request.getString("command");
                if(Set.of("tracking_view","tracking_status","tracking_observation","track_start","track_stop","selfie_tracking").contains(command)&&!(camera instanceof NativeTracking))
                    throw new IllegalStateException("Native target selection is unavailable on this connection");
                switch(request.getString("command")) {
                    case "tracking_view":result=trackingView(args.getBoolean("object_target"));break;
                    case "tracking_status":result=((NativeTracking)camera).trackingStatus();break;
                    case "tracking_observation":result=((NativeTracking)camera).trackingObservation();break;
                    case "track_start":result=startTracking(args);break;
                    case "track_stop":result=((NativeTracking)camera).stopTracking(args.has("target_id")?args.getInt("target_id"):null);break;
                    case "selfie_tracking":result=((NativeTracking)camera).selfieTracking(args.has("enabled")?args.getBoolean("enabled"):null);break;
                    case "status":result=camera.status();break;
                    case "settings":{
                        if(!(camera instanceof PocketLink))throw new IllegalStateException("Recording settings require the Pocket Wi-Fi connection");
                        result=((PocketLink)camera).settings();break;
                    }
                    case "set_setting":{
                        if(!(camera instanceof PocketLink))throw new IllegalStateException("Recording settings require the Pocket Wi-Fi connection");
                        Runnable guard=commandGuard(args,audio.current());
                        result=((PocketLink)camera).setSetting(args.getString("setting"),args.getString("value"),guard);break;
                    }
                    case "command_audio":result=requireCommandAudio(audio.current());break;
                    case "picture":result=camera.picture();break;
                    case "vision_sources":result=phoneVision.sources();break;
                    case "vision_capture":{
                        result=phoneVision.picture(args.getString("source"),args.getDouble("zoom"),imageGeneration);
                        boolean front="front".equals(((Map<?,?>)result.get("source")).get("facing"));
                        log.accept(string(front?R.string.phone_image_front:R.string.phone_image_rear,NumberFormat.getInstance().format(result.get("zoom"))));break;
                    }
                    case "zoom":result=camera.zoom(args.has("factor")?args.getDouble("factor"):null);break;
                    case "move":result=camera.move(args.getString("direction"),args.optDouble("seconds",.4),args.optDouble("speed",.15));break;
                    case "stop":camera.stop();result=Map.of("stopped",true);break;
                    case "start_recording":result=camera.recording(true);break;
                    case "stop_recording":result=camera.recording(false);break;
                    case "voice_route":result=routeVoice(args.has("input")?args.getString("input"):null,args.has("output")?args.getString("output"):null);break;
                    case "voice_say":{
                        PhoneAudio current=audio.current();if(current==null)throw new IllegalStateException("No conversation audio is open");
                        result=current.say(args.getString("output"),android.util.Base64.decode(args.getString("pcm"),android.util.Base64.NO_WRAP),
                            args.getString("session"),args.getLong("epoch"));break;
                    }
                    case "audio_input_mode":{
                        PhoneAudio current=audio.current();
                        if(current==null)throw new IllegalStateException("Start a conversation before selecting its measurement microphone");
                        result=current.measurementInput(args.getBoolean("measurement"));break;
                    }
                    case "audio_input":{
                        PhoneAudio current=audio.current();
                        if(current==null)throw new IllegalStateException("Start a conversation before checking its microphone");
                        result=current.inputBarrier();break;
                    }
                    case "voice_status":{
                        PhoneAudio current=audio.current();if(current==null)throw new IllegalStateException("No conversation audio is open");
                        result=current.routeStatus();break;
                    }
                    case "aim":result=camera.aim(args.getDouble("pan_degrees"),args.isNull("tilt_degrees")?null:args.getDouble("tilt_degrees"));break;
                    case "suggestion_show":result=showSuggestion(args.getString("jpeg"));break;
                    default:throw new IllegalArgumentException("Unknown camera command");
                }
                response.put("ok",true).put("result",new JSONObject(result).put("service_ms",SystemClock.elapsedRealtime()-receivedAt));
                if(command.equals("vision_capture")) {
                    String serialized=response.toString();
                    phoneVision.deliver(imageGeneration,()->json(serialized));return;
                }
            }catch(Exception error){response.remove("result");response.put("ok",false).put("error",safe(error.getMessage()));}
            json(response);
        }catch(Exception error){fail(error);}
    }
    /** The AI's picture of a suggestion: checked to be a whole JPEG, then on screen until closed or replaced. */
    private Map<String,Object> showSuggestion(String encoded) {
        byte[] picture=android.util.Base64.decode(encoded,android.util.Base64.NO_WRAP);
        android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        android.graphics.BitmapFactory.decodeByteArray(picture,0,picture.length,bounds);
        if(!"image/jpeg".equals(bounds.outMimeType)||bounds.outWidth<=0||bounds.outHeight<=0)throw new IllegalArgumentException("The suggestion is not a JPEG picture");
        suggestion=picture;changed.run();
        return Map.of("shown",true,"width",bounds.outWidth,"height",bounds.outHeight);
    }
    private Map<String,Object> routeVoice(String input,String output) throws Exception {
        PhoneAudio current=audio.current();
        if(current==null)throw new IllegalStateException("No conversation audio is open");
        Map<String,Object> result=current.route(input,output);
        log.accept(string(R.string.audio_confirmed));changed.run();return result;
    }
    void selectAudio(String key,boolean input) {
        PhoneAudio selected=audio.current();
        if(talking&&selected==null){log.accept(string(R.string.wait_audio));return;}
        audioWork.execute(()->{
            try {
                if(selected!=null) {
                    if(audio.current()!=selected)throw new IllegalStateException("The conversation changed before the audio selection");
                    routeVoice(input?key:null,input?null:key);
                } else {
                    AudioDevices.find(context.getSystemService(android.media.AudioManager.class),key,input);
                    AudioDevices.save(context,input?key:AudioDevices.selected(context,true),input?AudioDevices.selected(context,false):key);
                    log.accept(string(R.string.audio_saved_live));changed.run();
                }
            }catch(Exception error){log.accept(string(R.string.audio_selection_error,safe(error.getMessage())));}
        });
    }
    /** The person turns the camera with the on-screen stick: rates -1..1, 0, 0 stops. Runs on this phone. */
    void steer(double pan,double tilt) {
        CameraConnection current=camera;
        if(!ready||current==null||closing.get())return;
        try{stick.execute(()->{try{current.steer(pan,tilt);}catch(Exception error){log.accept(string(R.string.stick_error,safe(error.getMessage())));}});}
        catch(RejectedExecutionException closed){/* the session is closing: the camera stops with it */}
    }
    void startTalking(boolean vision,String brain,boolean coaching) {
        try {
            if(!ready||talking)throw new IllegalStateException("Connect the camera before starting a conversation");
            Brain selected=brains.stream().filter(offered->offered.id.equals(brain)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("Choose a voice brain the server offers"));
            if(coaching&&(!vision||!selected.proactiveVideo))throw new IllegalArgumentException("Pocket visual coaching needs image sharing and a compatible model");
            audio.request();talking=voiceUsed=true;voicePhase="preparing";brainId=brain;this.vision=vision;
            pocketCoaching=coaching;reportedRecording=null;
            android.content.SharedPreferences commandPreferences=context.getSharedPreferences("voice_commands",Context.MODE_PRIVATE);
            commandsRequireHeadset=commandPreferences.getBoolean("require_headset",true);
            int authorizationSeconds=commandPreferences.getInt("authorization_seconds",0);VoiceCommandOptions.index(authorizationSeconds);
            JSONObject policy=new JSONObject().put("require_headset",commandsRequireHeadset)
                .put("require_confirmation",commandPreferences.getBoolean("require_confirmation",true)).put("authorization_seconds",authorizationSeconds);
            // The language and custom instructions saved on this phone; the server checks the instructions first.
            ai.context(url,brain);
            AiPreferences.Review check=ai.review();String custom=check.text();
            if(!custom.isEmpty()){customChecks.put("start",check);ai.checking(check);}
            json(new JSONObject().put("type","start").put("vision",vision?"on-demand":"off").put("brain",brain)
                .put("pocket_coaching",coaching).put("command_policy",policy)
                .put("ai_language",ai.language()).put("custom_instructions",custom));
        }
        catch(Exception error){fail(error);}
    }
    /** Asks the server to check the saved custom instructions now, with a model of the picked brain's provider; its
     *  verdict arrives as custom_instructions_review. Offline, or while the picked brain is no longer offered, they
     *  wait for the next connection or the start of a conversation. */
    synchronized void checkCustomInstructions() {
        try {
            Brain brain=Brains.chosen(brains,Brains.picked(context));
            ai.context(url,brain==null?Brains.picked(context):brain.id);
            if(!ready||brain==null||!ai.needsCheck())return;
            AiPreferences.Review check=ai.review();String text=check.text();
            String id="custom-"+(++customCheck);
            customChecks.put(id,check);ai.checking(check);
            json(new JSONObject().put("type","review_custom_instructions").put("id",id).put("text",text).put("brain",brain.id));
            changed.run();
        }
        catch(Exception error){fail(error);}
    }
    /** The phone's own audio failed or was taken (a call, another app): end the voice, keep the camera. */
    void endVoice(Exception error) {
        synchronized(audio) {
            if(closing.get()||!talking||"ending".equals(voicePhase))return;
            voicePhase="ending";
            phoneVision.cancel();
            // Audio threads report their own failures here; they cannot wait for themselves to stop.
            releaseAudio();
            log.accept(string(R.string.voice_stopped,safe(error.getMessage())));
            // The server reports this reason back with voice_ended: a call is not the person ending it.
            try{json(new JSONObject().put("type","voice_stop").put("reason",safe(error.getMessage())));}catch(Exception failure){fail(failure);}
        }
    }
    void stopVoice(){endVoice(new IllegalStateException(string(R.string.voice_ended_by_you)));}
    /** Releases the phone audio on its own thread, before the next voice opens it again. */
    private void releaseAudio() {
        PhoneAudio current=audio.cancel();
        if(current==null)return;
        current.stopNow();
        Runnable release=()->{try{current.close();}catch(Exception error){log.accept(string(R.string.audio_close_failed,safe(error.getMessage())));}};
        try{audioWork.execute(release);}catch(RejectedExecutionException closed){release.run();}
    }
    void control(String command,JSONObject arguments) {
        try {
            if(!ready)throw new IllegalStateException("Camera is not connected");
            boolean stop=command.equals("stop");
            if(pendingControl!=null&&!stop){log.accept(string(R.string.wait_command));return;}
            String id="manual-"+SystemClock.elapsedRealtimeNanos();if(!stop)pendingControl=id;
            json(new JSONObject().put("type","control").put("id",id).put("command",command).put("arguments",arguments));
            log.accept(string(R.string.waiting_confirmation));
        }
        catch(Exception error){fail(error);}
    }
    private String safe(String value){return value==null?string(R.string.unknown_error):value.replace(token,"[redacted]");}
    private String string(int id,Object... args){return context.getString(id,args);}
    private WebSocket connection() {
        if(socket==null||closing.get())throw new IllegalStateException("Server connection is closed");
        return socket;
    }
    @Override public void binary(byte[] bytes){
        WebSocket current=connection();
        // Send a physical REC transition on the same ordered link before its microphone packet.
        if(camera instanceof PocketLink pocket) {
            Boolean recording=pocket.recordingForVoice();
            if(recording!=null&&!recording.equals(reportedRecording)){
                json(new JSONObject(Map.of("type","recording_state","recording",recording)));
                reportedRecording=recording;
            }
        }
        // Only microphone audio is held to the backlog: a voice_stop, a camera reply or a playback report must
        // still pass the slow uplink, or a stalled voice would take the camera session down with it.
        backlog.check(current.queueSize(),SystemClock.elapsedRealtime());
        if(!current.send(ByteString.of(bytes)))throw new IllegalStateException("Could not send microphone audio");
    }
    @Override public void json(JSONObject message){json(message.toString());}
    private void json(String message){if(!connection().send(message))throw new IllegalStateException("Could not send companion message");}
    void fail(Exception error){close(string(R.string.stopped,safe(error.getMessage())));}
    void close(String reason) {
        if(!closing.compareAndSet(false,true))return;ready=false;preview=null;
        // Checks this connection asked for stay unanswered: their text is unchecked again for the next connection.
        for(AiPreferences.Review check:customChecks.values())ai.stopChecking(check);
        protocolReady.completeExceptionally(new IllegalStateException(string(R.string.protocol_incompatible)));
        releaseAudio();
        phoneVision.close();phonePictures.shutdownNow();
        reason=safe(reason);android.util.Log.i("Jibwing",reason);log.accept(reason);monitor.shutdownNow();
        new Thread(()->{
            Exception error=null;
            try {
                actions.shutdownNow();io.shutdownNow();stick.shutdownNow();
                // Let any bounded opening stage finish before releasing its resources.
                startup.shutdownNow();startup.awaitTermination(15,TimeUnit.SECONDS);
                if(socket!=null)socket.close(1000,"Companion stopped");
                // A voice released just before still closes there; it holds no camera resource.
                audioWork.shutdown();audioWork.awaitTermination(5,TimeUnit.SECONDS);
                if(camera!=null)try{camera.close();}catch(Exception failure){error=failure;}
                if(bluetooth!=null)bluetooth.close();if(networks!=null)networks.close();
                if(client!=null){client.dispatcher().executorService().shutdown();client.connectionPool().evictAll();}
            } catch(Exception failure){error=failure;}
            finally {if(error!=null)log.accept(string(R.string.check_pocket,safe(error.getMessage())));finished.run();}
        },"Companion-close").start();
    }
}
