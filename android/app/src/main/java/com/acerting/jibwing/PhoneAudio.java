package com.acerting.jibwing;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.*;
import android.media.audiofx.AcousticEchoCanceler;
import android.os.SystemClock;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.json.JSONObject;

/** Mono PCM with independently requested and verified microphone and speaker endpoints. */
@SuppressLint("MissingPermission")
final class PhoneAudio implements AutoCloseable {
    interface Sender {void binary(byte[] bytes);void json(JSONObject message);}
    private static final long ROUTE_CONFIRM_MS=4000;
    private final AudioManager manager;
    private final Context context;
    private volatile RecordingInput measurement;
    private AudioRecord microphone;
    private AudioTrack speaker;
    private volatile String inputKey,outputKey;
    private volatile String activeOutputKey;
    private final String session=java.util.UUID.randomUUID().toString();
    private final java.util.concurrent.atomic.AtomicLong routeRevision=new java.util.concurrent.atomic.AtomicLong();
    private volatile boolean routing,stopping;
    private volatile boolean inputSwitching;
    private volatile int captureRevision;
    private AudioDeviceCallback devices;
    private final Object routeLock=new Object();
    private int cancellation;
    private AudioFocusRequest focus;
    private AcousticEchoCanceler echo;
    private AudioManager.AudioRecordingCallback silenced;
    private final Object inputLock=new Object();
    private AudioRecordingConfiguration inputConfiguration;
    private int inputGeneration;
    private final AtomicReference<CompletableFuture<java.util.Map<String,Object>>> inputMark=new AtomicReference<>();
    private final Sender sender;private final Consumer<Exception> fail;
    private final int inputRate,outputRate;
    // Guards the track, the queue and the epoch. Never held while waiting for room in the track, so clear()
    // and close() always get it at once.
    private final Object playbackLock=new Object();
    // 20 ms packets: eight seconds absorbs the burst that follows a cellular stall.
    private final ArrayBlockingQueue<byte[]> playback=new ArrayBlockingQueue<>(400);
    private volatile boolean closed;private volatile int epoch;
    private long framesWritten,receivedBytes;
    private Thread capture,render;

    PhoneAudio(Context context,int inputRate,int outputRate,String inputKey,String outputKey,Sender sender,Consumer<Exception> fail) throws Exception {
        if(inputRate<8000||inputRate>48000||outputRate<8000||outputRate>48000||inputRate%50!=0)
            throw new IllegalArgumentException("Unsupported voice sample rate");
        this.context=context;this.inputRate=inputRate;this.outputRate=outputRate;this.sender=sender;this.fail=fail;
        this.inputKey=inputKey;this.outputKey=outputKey;
        manager=context.getSystemService(AudioManager.class);
        try {
        manager.setMode(AudioManager.MODE_IN_COMMUNICATION);
        AudioAttributes attributes=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes)
            // A call (its ringtone first) or a voice assistant takes the audio for a while, another conversation
            // app for good: both end the voice. A notification or a navigation prompt only ducks it (CAN_DUCK).
            .setOnAudioFocusChangeListener(change->{
                if((change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)&&!closed)
                    fail.accept(new IllegalStateException("A call or another app took the audio"));
            }).build();
        if(manager.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)throw new IllegalStateException("Phone audio focus was refused");
        int micBuffer=AudioRecord.getMinBufferSize(inputRate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(micBuffer<=0)throw new IllegalStateException("Phone does not support the requested voice format");
        microphone=new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(inputRate).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(Math.max(micBuffer*2,inputRate/5)).build();
        if(microphone.getState()!=AudioRecord.STATE_INITIALIZED)
            throw new IllegalStateException("Phone audio could not be initialized");
        echo=AcousticEchoCanceler.isAvailable()?AcousticEchoCanceler.create(microphone.getAudioSessionId()):null;
        if(echo!=null&&echo.setEnabled(true)!=0)throw new IllegalStateException("Could not enable phone echo cancellation");
        // During a call Android keeps the microphone open but gives this app silence; the conversation could not
        // hear anyone, so it ends instead of spending voice minutes on nothing.
        int session=microphone.getAudioSessionId();
        silenced=new AudioManager.AudioRecordingCallback(){
            @Override public void onRecordingConfigChanged(List<AudioRecordingConfiguration> configurations) {
                for(AudioRecordingConfiguration configuration:configurations) {
                    if(configuration.getClientAudioSessionId()!=session)continue;
                    observeInput(configuration);
                    if(configuration.isClientSilenced()&&!closed&&!routing)fail.accept(new IllegalStateException("A call or another app took the microphone"));
                }
            }
        };
        microphone.registerAudioRecordingCallback(Runnable::run,silenced);
        routing=true;
        switchDevices(inputKey,outputKey);
        routing=false;
        devices=new AudioDeviceCallback(){
            @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added){publishRoutes();}
            @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed){
                for(AudioDeviceInfo device:removed) {
                    String key=AudioDevices.key(device);
                    if(key.equals(inputKey)||key.equals(outputKey)||key.equals(activeOutputKey)) {
                        stopNow();fail.accept(new IllegalStateException("A selected audio device disconnected; voice stopped"));return;
                    }
                }
                publishRoutes();
            }
        };
        manager.registerAudioDeviceCallback(devices,new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch(Exception error) {try{close();}catch(Exception cleanup){error.addSuppressed(cleanup);}throw error;}
    }
    void start() {
        capture=new Thread(()->{
            try {
                byte[] pcm=new byte[inputRate*2/50];
                while(!closed) {
                    int revision;
                    synchronized(inputLock){revision=inputSwitching?-1:captureRevision;}
                    if(revision<0){Thread.sleep(10);continue;}
                    int read=microphone.read(pcm,0,pcm.length,AudioRecord.READ_BLOCKING);
                    synchronized(inputLock) {
                        if(inputSwitching||revision!=captureRevision)continue;
                        if(read<=0){if(closed||stopping)return;throw new IllegalStateException("Phone microphone failed ("+read+")");}
                        byte[] packet=new byte[read+1];packet[0]=1;System.arraycopy(pcm,0,packet,1,read);sendInput(null,packet);
                    }
                }
            } catch(Exception error){if(!closed)fail.accept(error);}
        },"Companion-microphone");
        render=new Thread(()->{
            try {
                long reportAt=0;
                while(!closed) {
                    if(routing){Thread.sleep(10);continue;}
                    byte[] packet=playback.poll(20,TimeUnit.MILLISECONDS);
                    if(packet!=null)play(packet);
                    if(SystemClock.elapsedRealtime()-reportAt>=100) {
                        JSONObject report;
                        synchronized(playbackLock) {
                            if(routing)continue;
                            requireRoutes(outputKey);
                            long queued=Math.max(0,framesWritten-Integer.toUnsignedLong(speaker.getPlaybackHeadPosition()));
                            double seconds=queued/(double)outputRate+playback.size()*.02;
                            // received_ms lets the server count the speech still on its way here.
                            report=new JSONObject().put("type","playback").put("epoch",Integer.toUnsignedLong(epoch))
                                .put("queued_ms",seconds*1000).put("received_ms",receivedBytes/2.0/outputRate*1000);
                        }
                        sender.json(report);reportAt=SystemClock.elapsedRealtime();
                    }
                }
            } catch(Exception error){if(!closed)fail.accept(error);}
        },"Companion-headphones");
        capture.start();render.start();
    }
    /** Writes one packet of the current epoch; waits for room in the track outside the lock. */
    private void play(byte[] packet) throws InterruptedException {
        int packetEpoch=ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN).getInt(1);
        int offset=5;
        while(offset<packet.length&&!closed) {
            synchronized(playbackLock) {
                // An interruption cleared this epoch: none of its audio may reach the track after the flush.
                if(packetEpoch!=epoch||stopping)return;
                if(!routing) {
                    requireRoutes(outputKey);
                    int written=speaker.write(packet,offset,packet.length-offset,AudioTrack.WRITE_NON_BLOCKING);
                    if(written<0)throw new IllegalStateException("Voice playback failed ("+written+")");
                    offset+=written;framesWritten+=written/2;
                }
            }
            if(offset<packet.length)Thread.sleep(5);
        }
    }
    void enqueue(byte[] packet) {
        if(packet.length<7||packet[0]!=2||(packet.length-5)%2!=0||packet.length>outputRate/5+5)
            throw new IllegalArgumentException("Invalid speaker audio packet");
        synchronized(playbackLock) {
            // Speech of an interrupted epoch that was still on its way is dropped here.
            if(ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN).getInt(1)!=epoch)return;
            if(!playback.offer(packet))throw new IllegalStateException("Phone speaker exceeded its eight-second buffer");
            receivedBytes+=packet.length-5;
        }
    }
    private void requireOpen() {
        if(closed||stopping)throw new IllegalStateException("Conversation audio is closed");
    }
    private boolean matches(AudioDeviceInfo device,String key) {return device!=null&&AudioDevices.key(device).equals(key);}
    private void requireRoutes(String expectedOutput) {
        requireOpen();
        if((measurement==null&&!matches(microphone.getRoutedDevice(),inputKey))||!matches(speaker.getRoutedDevice(),expectedOutput)) {
            stopNow();
            throw new IllegalStateException("Android changed or refused the selected microphone/speaker combination; choose another combination");
        }
    }
    /** No speech is written until both active devices match. Android accepting a preference is insufficient. */
    private void switchDevices(String input,String output) throws Exception {
        requireOpen();
        AudioDeviceInfo mic=AudioDevices.find(manager,input,true),out=AudioDevices.find(manager,output,false);
        AudioDeviceInfo communication=AudioDevices.communication(manager,mic,out);
        synchronized(playbackLock) {
            // Nothing queued for the old destination may be moved by Android's global communication change.
            if(speaker!=null){speaker.setVolume(0);speaker.pause();speaker.flush();speaker.release();speaker=null;}
            activeOutputKey=output;
        }
        AudioDeviceInfo previousCommunication=manager.getCommunicationDevice();
        boolean changeCommunication=previousCommunication==null||previousCommunication.getId()!=communication.getId();
        boolean restart=microphone.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING
            ||!matches(microphone.getRoutedDevice(),input)||changeCommunication;
        if(restart) {
            synchronized(inputLock){inputSwitching=true;captureRevision++;}
            try {
                if(microphone.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)microphone.stop();
                if((changeCommunication&&!manager.setCommunicationDevice(communication))||!microphone.setPreferredDevice(mic))
                    throw new IllegalStateException("Android refused the selected microphone connection");
                microphone.startRecording();
            } finally {synchronized(inputLock){inputSwitching=false;}}
        }
        int buffer=AudioTrack.getMinBufferSize(outputRate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(buffer<=0)throw new IllegalStateException("Phone does not support the requested voice output format");
        synchronized(playbackLock) {
            speaker=new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioDevices.usage(out)).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(outputRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(Math.max(buffer*2,outputRate/5)).setTransferMode(AudioTrack.MODE_STREAM).build();
            if(speaker.getState()!=AudioTrack.STATE_INITIALIZED||!speaker.setPreferredDevice(out))
                throw new IllegalStateException("Android refused the selected speaker");
            speaker.setVolume(0);speaker.play();framesWritten=0;
        }
        byte[] silence=new byte[outputRate*2/50];
        long deadline=SystemClock.elapsedRealtime()+ROUTE_CONFIRM_MS;
        while(true) {
            requireOpen();
            synchronized(playbackLock) {
                if(speaker.write(silence,0,silence.length,AudioTrack.WRITE_NON_BLOCKING)<0)
                    throw new IllegalStateException("Could not prime the selected speaker");
                if(matches(microphone.getRoutedDevice(),input)&&matches(speaker.getRoutedDevice(),output)) {
                    speaker.pause();speaker.flush();speaker.play();speaker.setVolume(1);return;
                }
            }
            if(SystemClock.elapsedRealtime()>=deadline) {
                AudioDeviceInfo actualInput=microphone.getRoutedDevice(),actualOutput=speaker.getRoutedDevice();
                throw new IllegalStateException("Requested "+AudioDevices.label(context,mic)+" and "+AudioDevices.label(context,out)+
                    "; Android reports "+(actualInput==null?"no microphone":AudioDevices.label(context,actualInput))+
                    " and "+(actualOutput==null?"no speaker":AudioDevices.label(context,actualOutput))+". Choose another combination");
            }
            Thread.sleep(20);
        }
    }
    private void drainTrack() throws Exception {
        long deadline=SystemClock.elapsedRealtime()+3000;
        while(true) {
            requireOpen();
            synchronized(playbackLock) {
                if(framesWritten<=Integer.toUnsignedLong(speaker.getPlaybackHeadPosition()))return;
            }
            if(SystemClock.elapsedRealtime()>=deadline)throw new IllegalStateException("The previous speaker did not finish playing");
            Thread.sleep(10);
        }
    }
    /** Empty keys keep that endpoint; changes apply only after both actual routes have been verified. */
    java.util.Map<String,Object> route(String input,String output) throws Exception {
        synchronized(routeLock) {
            requireOpen();
            if(measurement!=null)throw new IllegalStateException("Finish the audio check before changing its microphone");
            String nextInput=input==null?inputKey:input,nextOutput=output==null?outputKey:output;
            AudioDevices.find(manager,nextInput,true);AudioDevices.find(manager,nextOutput,false);
            if(nextInput.equals(inputKey)&&nextOutput.equals(outputKey))return routeStatus();
            synchronized(playbackLock){routing=true;}
            try {
                drainTrack();routeRevision.incrementAndGet();switchDevices(nextInput,nextOutput);
                inputKey=nextInput;outputKey=nextOutput;
                AudioDevices.save(context,inputKey,outputKey);
            } catch(Exception error){stopNow();fail.accept(error);throw error;}
            finally {routing=false;}
            publishRoutes();return routeStatus();
        }
    }
    java.util.Map<String,Object> routeStatus() {
        synchronized(playbackLock) {
            requireOpen();
            if(routing)throw new IllegalStateException("Audio routing is changing; wait for it to finish");
            requireRoutes(outputKey);
            return java.util.Map.of("session",session,"epoch",Integer.toUnsignedLong(epoch),"route_revision",routeRevision.get(),"observed_ns",SystemClock.elapsedRealtimeNanos(),
                "input",AudioDevices.describe(context,microphone.getRoutedDevice()),"output",AudioDevices.describe(context,speaker.getRoutedDevice()),
                "inputs",AudioDevices.describe(context,manager,true),"outputs",AudioDevices.describe(context,manager,false));
        }
    }
    private void publishRoutes() {
        try{
            java.util.Map<String,Object> state;
            synchronized(playbackLock){
                if(closed||stopping||routing)return;
                state=routeStatus();
            }
            sender.json(new JSONObject().put("type","audio_routes").put("state",new JSONObject(state)));
        }
        catch(Exception error){stopNow();fail.accept(error);}
    }
    /** One bounded phrase uses a temporary output; queued normal speech waits for the original output. */
    java.util.Map<String,Object> say(String target,byte[] pcm,String expectedSession,long expectedEpoch) throws Exception {
        if(pcm.length==0||pcm.length%2!=0||pcm.length>outputRate*2*30)throw new IllegalArgumentException("A routed phrase must be at most 30 seconds of PCM16");
        synchronized(routeLock) {
            requireOpen();
            if(measurement!=null)throw new IllegalStateException("Finish the audio check before speaking through another output");
            AudioDevices.find(manager,target,false);
            int ticket;
            synchronized(playbackLock){
                if(!session.equals(expectedSession)||Integer.toUnsignedLong(epoch)!=expectedEpoch)
                    throw new IllegalStateException("The routed phrase belongs to an interrupted or previous conversation");
                ticket=cancellation;routing=true;
            }
            Exception failure=null;
            try {
                drainTrack();if(!target.equals(outputKey))routeRevision.incrementAndGet();switchDevices(inputKey,target);
                int offset=0;long writtenFrames=0,deadline=SystemClock.elapsedRealtime()+35000;
                while(true) {
                    requireOpen();
                    synchronized(playbackLock) {
                        if(ticket!=cancellation)throw new InterruptedException("The routed phrase was interrupted");
                        requireRoutes(target);
                        if(offset<pcm.length) {
                            int count=speaker.write(pcm,offset,Math.min(outputRate*2/50,pcm.length-offset),AudioTrack.WRITE_NON_BLOCKING);
                            if(count<0)throw new IllegalStateException("Routed speech playback failed");
                            offset+=count;writtenFrames+=count/2;
                        }
                        if(offset==pcm.length&&Integer.toUnsignedLong(speaker.getPlaybackHeadPosition())>=writtenFrames)break;
                    }
                    if(SystemClock.elapsedRealtime()>=deadline)throw new IllegalStateException("Routed speech playback timed out");
                    Thread.sleep(10);
                }
            }catch(Exception error){
                failure=error;
                synchronized(playbackLock){if(speaker!=null){speaker.setVolume(0);speaker.pause();speaker.flush();}}
                if(!(error instanceof InterruptedException)){stopNow();fail.accept(error);}
            }
            finally {
                // Interruption restores the default too; stop/close releases everything instead.
                if(!closed&&!stopping)try{switchDevices(inputKey,outputKey);}
                    catch(Exception restore){if(failure!=null)restore.addSuppressed(failure);failure=restore;stopNow();fail.accept(restore);}
                routing=false;
            }
            if(failure!=null) {
                if(!(failure instanceof InterruptedException)&&!stopping){stopNow();fail.accept(failure);}
                throw failure;
            }
            publishRoutes();
            return java.util.Map.of("spoken",true,"output",AudioDevices.describe(context,AudioDevices.find(manager,target,false)),
                "default_restored",true,"audio",routeStatus());
        }
    }
    /** Immediate cancellation runs before queued audio work, including a long phrase, can delay Stop. */
    void stopNow() {
        stopping=true;
        synchronized(playbackLock) {
            cancellation++;playback.clear();
            if(speaker!=null&&speaker.getState()==AudioTrack.STATE_INITIALIZED){speaker.setVolume(0);speaker.pause();speaker.flush();}
        }
    }
    /** Check actual recording and playback routes, not merely connected or preferred devices. */
    java.util.Map<String,Object> commandAudio(boolean requireHeadset) {
        synchronized(playbackLock) {
            java.util.Map<String,Object> state=routeStatus();
            synchronized(inputLock) {
                if(inputSwitching||measurement!=null)
                    throw new IllegalStateException("Wait for the conversation microphone before changing settings or selecting an object");
                inputStatus();
                if(requireHeadset&&(!AudioDevices.headset(context,microphone.getRoutedDevice(),true)
                    ||!AudioDevices.headset(context,speaker.getRoutedDevice(),false)))
                    throw new IllegalStateException("Voice camera commands require a headset microphone and headset output. Select both under Conversation audio, or change the voice command option before starting voice");
            }
            return state;
        }
    }
    /** The gateway's reply follows a freshly sent microphone packet on the same ordered connection. */
    java.util.Map<String,Object> inputBarrier() throws Exception {
        if(closed)throw new IllegalStateException("Conversation audio is closed");
        CompletableFuture<java.util.Map<String,Object>> mark=new CompletableFuture<>();
        if(!inputMark.compareAndSet(null,mark))throw new IllegalStateException("A microphone input check is already pending");
        try{return mark.get(2,TimeUnit.SECONDS);}finally{inputMark.compareAndSet(mark,null);}
    }
    private void sendInput(RecordingInput source,byte[] packet) {
        synchronized(inputLock) {
            if(closed||stopping||inputSwitching||measurement!=source)return;
            if(source==null&&!matches(microphone.getRoutedDevice(),inputKey)) {
                if(routing)return;
                throw new IllegalStateException("Android changed the selected microphone; voice stopped");
            }
            sender.binary(packet);
            CompletableFuture<java.util.Map<String,Object>> mark=inputMark.getAndSet(null);
            if(mark!=null)try{mark.complete(java.util.Map.of("input",source==null?inputStatus():source.snapshot()));}
                catch(Exception error){mark.completeExceptionally(error);}
        }
    }
    java.util.Map<String,Object> measurementInput(boolean enabled) throws Exception {
        if(enabled) {
            if(closed||measurement!=null)throw new IllegalStateException("A phone measurement input cannot be opened now");
            routeRevision.incrementAndGet();
            RecordingInput prepared=new RecordingInput(context,inputRate,this::sendInput,fail);
            try {
                synchronized(inputLock) {
                    if(closed||measurement!=null)throw new IllegalStateException("The voice changed while opening its measurement input");
                    measurement=prepared;prepared.start();
                }
            }catch(Exception error){synchronized(inputLock){if(measurement==prepared)measurement=null;}prepared.close();throw error;}
        } else {
            RecordingInput previous;
            synchronized(inputLock){previous=measurement;measurement=null;}
            if(previous!=null)previous.close();
        }
        publishRoutes();return java.util.Map.of("measurement",enabled);
    }
    private void observeInput(AudioRecordingConfiguration configuration) {
        synchronized(inputLock) {
            if(!configuration.equals(inputConfiguration)){inputConfiguration=configuration;inputGeneration++;}
        }
    }
    private java.util.Map<String,Object> inputStatus() {
        synchronized(inputLock) {
            AudioRecordingConfiguration configuration=microphone.getActiveRecordingConfiguration();
            AudioDeviceInfo device=microphone.getRoutedDevice();
            if(configuration==null||device==null||configuration.isClientSilenced()||microphone.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)
                throw new IllegalStateException("Android has not confirmed an active microphone input");
            observeInput(configuration);
            int type=device.getType();
            String kind=type==AudioDeviceInfo.TYPE_BUILTIN_MIC?"phone":
                (type==AudioDeviceInfo.TYPE_BLUETOOTH_SCO||type==AudioDeviceInfo.TYPE_BLE_HEADSET)?"bluetooth":
                type==AudioDeviceInfo.TYPE_WIRED_HEADSET?"wired":
                (type==AudioDeviceInfo.TYPE_USB_DEVICE||type==AudioDeviceInfo.TYPE_USB_HEADSET||type==AudioDeviceInfo.TYPE_USB_ACCESSORY)?"usb":"other";
            return java.util.Map.of("kind",kind,"device_id",device.getId(),"generation",inputGeneration,
                "sample_rate_hz",inputRate,"device_sample_rate_hz",configuration.getFormat().getSampleRate(),"source","voice_communication",
                "echo_cancellation_enabled",echo!=null&&echo.getEnabled(),"effective_source",RecordingInput.sourceName(configuration.getAudioSource()),
                "client_effects",RecordingInput.effectTypes(configuration.getClientEffects()),"device_effects",RecordingInput.effectTypes(configuration.getEffects()));
        }
    }
    void clear(int newEpoch) {
        synchronized(playbackLock){
            cancellation++;epoch=newEpoch;playback.clear();framesWritten=receivedBytes=0;
            if(!closed&&!stopping&&speaker!=null){speaker.pause();speaker.flush();speaker.play();}
        }
    }
    @Override public void close() throws Exception {
        if(closed)return;stopNow();closed=true;
        if(devices!=null)manager.unregisterAudioDeviceCallback(devices);
        CompletableFuture<java.util.Map<String,Object>> mark=inputMark.getAndSet(null);
        if(mark!=null)mark.completeExceptionally(new IllegalStateException("Conversation audio closed during its input check"));
        Exception measurementError=null;
        try{measurementInput(false);}catch(Exception error){measurementError=error;}
        if(microphone!=null&&silenced!=null)microphone.unregisterAudioRecordingCallback(silenced);
        if(microphone!=null&&microphone.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)microphone.stop();
        synchronized(playbackLock){if(speaker!=null&&speaker.getState()==AudioTrack.STATE_INITIALIZED){speaker.pause();speaker.flush();}playback.clear();}
        if(capture!=null)capture.join(1500);if(render!=null)render.join(1500);
        if(echo!=null)echo.release();if(microphone!=null)microphone.release();if(speaker!=null)speaker.release();
        if(focus!=null)manager.abandonAudioFocusRequest(focus);manager.clearCommunicationDevice();manager.setMode(AudioManager.MODE_NORMAL);
        if((capture!=null&&capture.isAlive())||(render!=null&&render.isAlive()))throw new IllegalStateException("Phone audio did not stop");
        if(measurementError!=null)throw measurementError;
    }
}
