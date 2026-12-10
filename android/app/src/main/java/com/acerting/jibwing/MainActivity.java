package com.acerting.jibwing;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.media.*;
import android.net.wifi.WifiManager;
import android.os.*;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;

@SuppressLint("MissingPermission")
public final class MainActivity extends Activity {
    private static final String USB_PERMISSION="com.acerting.jibwing.USB_PERMISSION";
    private final Handler main=new Handler(Looper.getMainLooper());
    private CompanionScreen screen;private SharedPreferences settings;private AiPreferences ai;
    private SuggestionView suggestion;
    private boolean usbMode,wifiNeedsSeparateInternet,manualShown;private String message="";
    /** The Settings page is shown instead of the main one, whose scroll position waits for the way back. */
    private boolean settingsPage,showPreview;private int mainScroll;
    private final OnBackInvokedCallback backFromSettings=this::closeSettings;
    private CompanionService service;private boolean bound;
    private Runnable afterPermissions,scanTimeout;private BluetoothLeScanner scanner;private ScanCallback scanCallback;
    private final BroadcastReceiver usbPermission=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(!USB_PERMISSION.equals(intent.getAction()))return;
            if(intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED,false))connect();
            else update(getString(R.string.usb_denied));
        }
    };
    private final ServiceConnection connection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder binder){service=((CompanionService.LocalBinder)binder).service();service.showPreview(showPreview);update(service.news());service.observe(MainActivity.this::update);}
        @Override public void onServiceDisconnected(ComponentName name){service=null;update(getString(R.string.service_disconnected));}
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        registerReceiver(usbPermission,new IntentFilter(USB_PERMISSION),RECEIVER_NOT_EXPORTED);
        screen=new CompanionScreen(this);settings=getPreferences(MODE_PRIVATE);ai=new AiPreferences(this);
        suggestion=SuggestionView.over(screen.viewfinder,()->{if(service!=null)service.dismissSuggestion();update(null);});
        usbMode=settings.getBoolean("usb",false);
        screen.settingsButton.setOnClickListener(view->openSettings(null));
        screen.back.setOnClickListener(view->closeSettings());
        screen.pocketRow.setOnClickListener(view->openSettings(screen.pocketSection));
        screen.serverRow.setOnClickListener(view->openSettings(screen.serverSection));
        screen.audioRow.setOnClickListener(view->openSettings(screen.audioSection));
        screen.modeSimple.setOnClickListener(view->{settings.edit().putBoolean("advanced",false).apply();update(null);});
        screen.modeAdvanced.setOnClickListener(view->{settings.edit().putBoolean("advanced",true).apply();update(null);});
        screen.keepScreenOn.setChecked(settings.getBoolean("keepScreenOn",false));keepScreenOn(screen.keepScreenOn.isChecked());
        screen.keepScreenOn.setOnCheckedChangeListener((button,checked)->{settings.edit().putBoolean("keepScreenOn",checked).apply();keepScreenOn(checked);});
        // The eye on the picture hides or shows it; a hidden one is also a tap on the compact viewfinder away.
        showPreview=settings.getBoolean("showPreview",true);
        screen.previewToggle.setOnClickListener(view->showPreview(!showPreview));
        screen.viewfinder.setOnClickListener(view->showPreview(true));
        screen.phoneCameras.setChecked(settings.getBoolean("phoneCameras",false));
        screen.phoneCameras.setOnCheckedChangeListener((button,checked)->settings.edit().putBoolean("phoneCameras",checked).apply());
        wifiNeedsSeparateInternet=!getSystemService(WifiManager.class).isStaConcurrencyForLocalOnlyConnectionsSupported();

        screen.modeUsb.setOnClickListener(view->selectMode(true));
        screen.modeWifi.setOnClickListener(view->selectMode(false));
        screen.scan.setOnClickListener(view->permissions(this::scan));
        screen.importPairing.setOnClickListener(view->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json"),2));
        screen.forgetPairing.setOnClickListener(view->{
            if(service!=null&&service.active()){update(getString(R.string.disconnect_before_forget));return;}
            try{Files.deleteIfExists(pairingFile().toPath());Brains.forget(this);screen.url.setText("");screen.token.setText("");update(getString(R.string.pairing_forgotten));}
            catch(Exception error){update(getString(R.string.pairing_forget_failed));}
        });
        screen.manualToggle.setOnClickListener(view->{manualShown=!manualShown;screen.manual(manualShown);});
        // Another server offers other brains: the row shows the ones kept for this one.
        screen.url.addTextChangedListener(afterEdit(text->{showPairing();update(null);}));
        screen.token.addTextChangedListener(afterEdit(text->update(null)));
        screen.cellular.setChecked(settings.getBoolean("cellular",true));
        screen.cellular.setOnCheckedChangeListener((button,checked)->settings.edit().putBoolean("cellular",checked).apply());
        screen.inputRoute.setOnClickListener(view->permissions(()->audioRoute(true)));
        screen.outputRoute.setOnClickListener(view->permissions(()->audioRoute(false)));
        SharedPreferences commandPreferences=getSharedPreferences("voice_commands",MODE_PRIVATE);
        screen.commandHeadset.setChecked(commandPreferences.getBoolean("require_headset",true));
        screen.commandConfirmation.setChecked(commandPreferences.getBoolean("require_confirmation",true));
        screen.commandHeadset.setOnCheckedChangeListener((button,checked)->commandPreferences.edit().putBoolean("require_headset",checked).apply());
        screen.commandConfirmation.setOnCheckedChangeListener((button,checked)->{commandPreferences.edit().putBoolean("require_confirmation",checked).apply();update(null);});
        ArrayAdapter<String> durations=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,VoiceCommandOptions.labels(this));
        durations.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        screen.authorizationDuration.setAdapter(durations);
        screen.authorizationDuration.setSelection(VoiceCommandOptions.index(commandPreferences.getInt("authorization_seconds",0)));
        screen.authorizationDuration.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,View view,int position,long id){
                commandPreferences.edit().putInt("authorization_seconds",VoiceCommandOptions.SECONDS[position]).apply();
            }
            @Override public void onNothingSelected(AdapterView<?> parent){}
        });
        screen.connect.setOnClickListener(view->permissions(this::connect));
        screen.aiLanguageRow.setOnClickListener(view->chooseAiLanguage());
        screen.customInstructionsRow.setOnClickListener(view->editCustomInstructions());

        screen.talk.setOnClickListener(view->{
            if(service==null)return;
            if(service.talking()){service.stopVoice();update(null);return;}
            Gateway.Brain brain=chosenBrain();
            if(brain==null)return;
            service.talk(screen.vision.isChecked()&&brain.vision,brain.id,screen.pocketCoaching.isChecked());update(getString(R.string.starting_conversation,brain.label));
        });
        screen.brain.setOnClickListener(view->chooseBrain());
        screen.vision.setOnCheckedChangeListener((button,checked)->update(null));
        screen.setupBrain.setOnClickListener(view->chooseBrain());
        screen.disconnect.setOnClickListener(view->{if(service!=null)service.disconnect();});
        screen.stick.listener(new CameraStick.Listener(){
            @Override public void steer(double pan,double tilt){if(service!=null)service.steer(pan,tilt);}
            // About five degrees over USB: a tap is a visible nudge.
            @Override public void step(String direction){
                try{control("move",new JSONObject().put("direction",direction).put("seconds",.42).put("speed",.4));}catch(Exception error){update(error.getMessage());}
            }
            @Override public void stop(){control("stop",new JSONObject());}
        });
        screen.record.setOnClickListener(view->{
            JSONObject camera=service==null?null:service.cameraState();
            control(camera!=null&&camera.optBoolean("recording")?"stop_recording":"start_recording",new JSONObject());
        });
        screen.refresh.setOnClickListener(view->control("picture",new JSONObject()));

        // The Pocket found or typed last time stays chosen across restarts; a new one replaces it.
        screen.address.setText(settings.getString("address",""));
        screen.address.addTextChangedListener(afterEdit(text->{settings.edit().putString("address",text.trim()).apply();update(null);}));
        // Recreated on Settings (a rotation), the ScrollView itself restores how far that page was scrolled.
        if(state!=null){manualShown=state.getBoolean("manualShown");mainScroll=state.getInt("mainScroll");if(state.getBoolean("settingsPage"))settingsShown();}
        screen.mode(usbMode,wifiNeedsSeparateInternet);screen.manual(manualShown);
        if(pairingFile().exists()) {
            try(InputStream saved=openFileInput("server-pairing.json")){loadPairing(saved.readNBytes(4097));}
            catch(Exception error){update(getString(R.string.pairing_invalid));}
        }
        showPairing();
        update(null);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("settingsPage",settingsPage);state.putBoolean("manualShown",manualShown);state.putInt("mainScroll",mainScroll);
    }

    /** Runs after each edit of a text field. */
    private static TextWatcher afterEdit(java.util.function.Consumer<String> action) {
        return new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence text,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence text,int start,int before,int count){}
            @Override public void afterTextChanged(Editable text){action.accept(text.toString());}
        };
    }

    // Two pages in one screen: the back arrow and the system back gesture return from Settings to the main page.

    private void openSettings(View section) {
        if(!settingsPage){mainScroll=screen.scroll.getScrollY();settingsShown();}
        hideKeyboard();update(null);
        // After the page is laid out: its top, or the section that was tapped.
        screen.scroll.post(()->screen.scroll.scrollTo(0,section==null?0:top(section)));
    }
    private void settingsShown() {
        settingsPage=true;getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,backFromSettings);
    }
    private void closeSettings() {
        if(!settingsPage)return;
        settingsPage=false;getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backFromSettings);
        hideKeyboard();update(null);
        screen.scroll.post(()->screen.scroll.scrollTo(0,mainScroll));
    }
    private int top(View section) {
        int y=0;
        for(View view=section;view!=screen.scroll;view=(View)view.getParent())y+=view.getTop();
        return y;
    }
    private void hideKeyboard() {
        View focus=getCurrentFocus();
        if(focus==null)return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(),0);focus.clearFocus();
    }
    /** The picture on this phone only: sharing images with the AI does not change. */
    private void showPreview(boolean shown) {
        showPreview=shown;settings.edit().putBoolean("showPreview",shown).apply();
        if(service!=null)service.showPreview(shown);
        update(null);
    }
    /** Only while Jibwing is on screen: the window flag never keeps the phone awake in the background. */
    private void keepScreenOn(boolean on) {
        if(on)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=2||result!=RESULT_OK||data==null||data.getData()==null)return;
        try(InputStream input=getContentResolver().openInputStream(data.getData())) {
            if(input==null)throw new IllegalArgumentException("Cannot read the pairing file");
            byte[] bytes=input.readNBytes(4097);
            loadPairing(bytes);
            try(java.io.OutputStream saved=openFileOutput("server-pairing.json",MODE_PRIVATE)){saved.write(bytes);}
            update(getString(R.string.pairing_saved));
        }catch(Exception error){update(getString(R.string.pairing_import_failed));}
    }
    private File pairingFile(){return new File(getFilesDir(),"server-pairing.json");}
    private void loadPairing(byte[] bytes) throws Exception {
        if(bytes.length>4096)throw new IllegalArgumentException("The pairing file is too large");
        JSONObject pairing=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        String server=pairing.getString("url"),secret=pairing.getString("token");
        java.net.URI uri=java.net.URI.create(server);
        if(!"wss".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null||!"/session".equals(uri.getPath()))
            throw new IllegalArgumentException("The pairing file must contain a trusted WSS session URL");
        if(secret.length()<32||secret.length()>128||!secret.matches("[A-Za-z0-9_-]+"))throw new IllegalArgumentException("Invalid pairing token");
        screen.url.setText(server);screen.token.setText(secret);
    }
    private void showPairing(){screen.pairing(serverHost());}
    /** The host of the server URL, or null while there is none. */
    private String serverHost() {
        try{if(!screen.url.getText().toString().isBlank())return java.net.URI.create(screen.url.getText().toString().trim()).getHost();}catch(IllegalArgumentException ignored){}
        return null;
    }

    @Override protected void onStart(){super.onStart();bound=bindService(new Intent(this,CompanionService.class),connection,BIND_AUTO_CREATE);}
    // Headphones may have come or gone while the app was away. While the service is still binding, the screen waits for
    // onServiceConnected rather than flashing the offline page in the middle of a session.
    @Override protected void onResume(){super.onResume();if(service!=null||!bound)update(null);}
    @Override protected void onStop(){if(service!=null)service.observe(null);if(bound)unbindService(connection);bound=false;service=null;stopScan();super.onStop();}
    @Override protected void onDestroy(){
        if(settingsPage)getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backFromSettings);
        unregisterReceiver(usbPermission);super.onDestroy();
    }

    private void selectMode(boolean usb){saveMode(usb);update(null);}
    private void saveMode(boolean usb) {
        usbMode=usb;settings.edit().putBoolean("usb",usb).apply();
        if(usb)stopScan();
        screen.mode(usb,wifiNeedsSeparateInternet);
    }
    private void control(String command,JSONObject arguments){if(service!=null)service.control(command,arguments);}

    /** What the server offers: the fresh list of a connected session, else what it offered last time (kept on the
     *  phone, so a brain can be chosen before connecting, even offline). */
    private List<Gateway.Brain> offeredBrains() {
        if(service!=null&&service.ready())return service.brains();
        try{return Brains.saved(this,screen.url.getText().toString().trim());}
        catch(IllegalStateException unreadable){Brains.forget(this);message=unreadable.getMessage();return List.of();}
    }
    private Gateway.Brain chosenBrain(){return Brains.chosen(offeredBrains(),Brains.picked(this));}
    /** The brain in up to three steps: its family (Gemini Live, OpenAI Live, ElevenLabs Agent), then for an agent
     *  the model's provider (Claude, GPT…) and the model itself. A step with one choice is taken without asking. */
    private void chooseBrain() {
        List<Gateway.Brain> offered=offeredBrains();
        if(offered.isEmpty()){update(getString(R.string.brains_unknown_status));return;}
        chooseFamily(offered,chosenBrain());
    }
    private void chooseFamily(List<Gateway.Brain> offered,Gateway.Brain current) {
        pick(getString(R.string.brain_default),offered,brain->brain.family,brain->brain.family,current,null,family->chooseVendor(offered,family,current));
    }
    private void chooseVendor(List<Gateway.Brain> offered,String family,Gateway.Brain current) {
        List<Gateway.Brain> members=new ArrayList<>();
        for(Gateway.Brain brain:offered)if(brain.family.equals(family))members.add(brain);
        Runnable back=distinct(offered,brain->brain.family)>1?()->chooseFamily(offered,current):null;
        pick(getString(R.string.provider),members,brain->brain.vendor,brain->brain.vendor,current,back,vendor->chooseModel(offered,members,vendor,current));
    }
    private void chooseModel(List<Gateway.Brain> offered,List<Gateway.Brain> members,String vendor,Gateway.Brain current) {
        List<Gateway.Brain> models=new ArrayList<>();
        for(Gateway.Brain brain:members)if(brain.vendor.equals(vendor))models.add(brain);
        String family=members.get(0).family;
        // Back returns to the step that was shown: the providers, or the families when there was one provider.
        Runnable back=distinct(members,brain->brain.vendor)>1?()->chooseVendor(offered,family,current)
            :distinct(offered,brain->brain.family)>1?()->chooseFamily(offered,current):null;
        pick(vendor.isEmpty()?family:getString(R.string.vendor_model,vendor),models,brain->brain.id,
            brain->brain.vision?brain.choice:getString(R.string.voice_only,brain.choice),
            current,back,id->{
                // The label stays with the pick: if the server stops offering it, the screen still names it.
                String label=models.stream().filter(brain->brain.id.equals(id)).findFirst().orElseThrow().label;
                Brains.pick(this,id,label);update(null);
                if(service!=null&&ai.needsCheck())service.checkCustomInstructions();
            });
    }
    private static int distinct(List<Gateway.Brain> brains,java.util.function.Function<Gateway.Brain,String> key) {
        java.util.Set<String> keys=new java.util.HashSet<>();
        for(Gateway.Brain brain:brains)keys.add(key.apply(brain));
        return keys.size();
    }
    /** One step: the distinct keys of these brains, in the server's order, shown by label; the current brain's is
     *  checked. A step with one choice is taken without asking; ``back`` (bottom left) reopens the previous step. */
    private void pick(String title,List<Gateway.Brain> brains,java.util.function.Function<Gateway.Brain,String> key,
            java.util.function.Function<Gateway.Brain,String> label,Gateway.Brain current,Runnable back,java.util.function.Consumer<String> chosen) {
        List<String> keys=new ArrayList<>(),labels=new ArrayList<>();
        for(Gateway.Brain brain:brains)if(!keys.contains(key.apply(brain))){keys.add(key.apply(brain));labels.add(label.apply(brain));}
        if(keys.size()==1){chosen.accept(keys.get(0));return;}
        int checked=current==null?-1:keys.indexOf(key.apply(current));
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(labels.toArray(new String[0]),checked,(shown,index)->{
            shown.dismiss();chosen.accept(keys.get(index));
        }).setNegativeButton(R.string.cancel,null);
        if(back!=null)dialog.setNeutralButton(R.string.back,(shown,which)->back.run());
        dialog.show();
    }

    /** Redraws the screen; a null text keeps the current message. */
    private void update(String text) {
        if(text!=null)message=text;
        boolean active=service!=null&&service.active();
        // The running session decides the transport shown, whatever was last selected.
        if(active&&usbMode==service.canRecord())saveMode(!service.canRecord());
        CompanionScreen.State state=new CompanionScreen.State();
        state.active=active;state.message=message;state.usb=active?service.usb():usbMode;state.showPreview=showPreview;
        state.settingsPage=settingsPage;state.advanced=settings.getBoolean("advanced",false);
        state.address=screen.address.getText().toString().trim();state.serverHost=serverHost();
        state.tokenReady=screen.token.getText().toString().trim().length()>=32;
        if(service!=null) {
            state.ready=service.ready();state.talking=service.talking();state.controlsReady=service.controlsReady();state.canRecord=service.canRecord();
            state.camera=service.cameraState();state.preview=state.showPreview?service.preview():null;state.voicePhase=service.voicePhase();
            state.name=service.companionName();state.maxMinutes=service.maxMinutes();state.cameraLate=service.cameraLate();
            state.vision=service.vision();
            state.pocketCoaching=service.pocketCoaching();
        }
        if(state.talking){for(Gateway.Brain brain:service.brains())if(brain.id.equals(service.brainId()))state.brain=brain;}
        else {
            List<Gateway.Brain> offered=offeredBrains();String picked=Brains.picked(this);
            state.brainsKnown=!offered.isEmpty();state.brain=Brains.chosen(offered,picked);
            // A pick the server no longer offers stays named until another is chosen; nothing replaces it silently.
            if(state.brainsKnown&&state.brain==null)state.missingBrain=Brains.pickedLabel(this);
            state.message=message;
        }
        ai.context(screen.url.getText().toString().trim(),state.brain==null?Brains.picked(this):state.brain.id);
        state.aiLanguage=ai.language();state.custom=ai.custom();state.customStatus=ai.status();state.customReason=ai.reason();
        screen.render(state);
        suggestion.show(active?service.suggestion():null);
        screen.connect.setEnabled(!active);
    }

    private void permissions(Runnable action) {
        List<String> missing=new ArrayList<>();
        List<String> required=new ArrayList<>(List.of(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS));
        if(usbMode||screen.phoneCameras.isChecked())required.add(Manifest.permission.CAMERA);
        if(!usbMode)required.addAll(List.of(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.NEARBY_WIFI_DEVICES));
        for(String permission:required)
            if(checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED)missing.add(permission);
        if(missing.isEmpty()){action.run();return;}
        afterPermissions=action;requestPermissions(missing.toArray(new String[0]),1);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if(code!=1)return;
        for(int result:results)if(result!=PackageManager.PERMISSION_GRANTED){afterPermissions=null;update(getString(R.string.permissions_needed));return;}
        Runnable action=afterPermissions;afterPermissions=null;if(action!=null)action.run();
    }

    private void connect() {
        stopScan();
        String url=screen.url.getText().toString().trim(),token=screen.token.getText().toString().trim(),address=screen.address.getText().toString().trim();
        if(url.isBlank()||token.length()<32){update(getString(R.string.pairing_first));return;}
        if(!usbMode&&address.isEmpty()){update(getString(R.string.find_pocket_first));return;}
        if(usbMode){
            try{
                UsbDevice device=PocketUsb.device(this);UsbManager manager=getSystemService(UsbManager.class);
                if(!manager.hasPermission(device)){
                    manager.requestPermission(device,PendingIntent.getBroadcast(this,0,new Intent(USB_PERMISSION).setPackage(getPackageName()),
                        PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));return;
                }
            }catch(Exception error){update(error.getMessage());return;}
        }
        Intent intent=new Intent(this,CompanionService.class).putExtra("url",url).putExtra("token",token).putExtra("address",address)
            .putExtra("cellular",screen.cellular.isChecked()).putExtra("usb",usbMode)
            .putExtra("phoneCameras",screen.phoneCameras.isChecked())
            .putExtra("showPreview",showPreview);
        startForegroundService(intent);update(getString(R.string.connecting));screen.connect.setEnabled(false);
    }

    private void audioRoute(boolean input) {
        AudioManager manager=getSystemService(AudioManager.class);List<AudioDeviceInfo> devices=AudioDevices.list(manager,input);
        String[] labels=new String[devices.size()];int checked=-1;
        String selected=AudioDevices.selected(this,input);
        for(int i=0;i<devices.size();i++){labels[i]=AudioDevices.label(this,devices.get(i));if(AudioDevices.key(devices.get(i)).equals(selected))checked=i;}
        new AlertDialog.Builder(this).setTitle(input?R.string.conversation_microphone:R.string.speaker)
            .setSingleChoiceItems(labels,checked,(dialog,index)->{
                String key=AudioDevices.key(devices.get(index));dialog.dismiss();
                try{
                    if(service!=null&&service.active())service.selectAudio(key,input);
                    else {
                        AudioDevices.find(manager,key,input);
                        AudioDevices.save(this,input?key:AudioDevices.selected(this,true),input?AudioDevices.selected(this,false):key);
                        update(getString(R.string.audio_saved_offline));
                    }
                }catch(Exception error){update(error.getMessage());}
            }).setNegativeButton(R.string.cancel,null).show();
    }

    /** "Match how I speak" first, then every language the server knows, by its own name. */
    private void chooseAiLanguage() {
        String[] labels=new String[AiPreferences.CODES.length+1];
        labels[0]=getString(R.string.ai_language_auto);
        java.util.Locale screen=AiPreferences.screen(this);
        for(int i=0;i<AiPreferences.CODES.length;i++)labels[i+1]=AiPreferences.label(i,screen);
        String current=ai.language();
        int checked=AiPreferences.AUTO.equals(current)?0:AiPreferences.index(current)+1;
        new AlertDialog.Builder(this).setTitle(R.string.ai_language).setSingleChoiceItems(labels,checked,(dialog,index)->{
            dialog.dismiss();ai.language(index==0?AiPreferences.AUTO:AiPreferences.CODES[index-1]);update(getString(R.string.ai_language_saved));
        }).setNegativeButton(R.string.cancel,null).show();
    }
    /** Free text for the AI, up to the server's limit; saved on Save, never as it is typed. */
    private void editCustomInstructions() {
        int pad=Math.round(20*getResources().getDisplayMetrics().density);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(pad,pad/2,pad,0);
        TextView intro=new TextView(this);intro.setTextAppearance(R.style.Text_Detail);intro.setText(R.string.custom_instructions_intro);
        EditText text=new EditText(this);
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(AiPreferences.MAX_CUSTOM_CHARS)});
        text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setMinLines(4);text.setMaxLines(10);text.setGravity(Gravity.TOP|Gravity.START);
        text.setHint(R.string.custom_instructions_hint);text.setText(ai.custom());text.setSelection(text.length());
        TextView count=new TextView(this);count.setTextAppearance(R.style.Text_Caption);count.setGravity(Gravity.END);
        Runnable counted=()->count.setText(getString(R.string.custom_instructions_count,text.length(),AiPreferences.MAX_CUSTOM_CHARS));
        counted.run();text.addTextChangedListener(afterEdit(value->counted.run()));
        box.addView(intro);box.addView(text);box.addView(count);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(R.string.custom_instructions).setView(box)
            .setPositiveButton(R.string.save,(shown,which)->saveCustomInstructions(text.getText().toString()))
            .setNegativeButton(R.string.cancel,null);
        if(!ai.custom().isEmpty())dialog.setNeutralButton(R.string.clear,(shown,which)->saveCustomInstructions(""));
        dialog.show();
    }
    /** Connected, the server checks new instructions at once; offline, at the next connection. */
    private void saveCustomInstructions(String value) {
        boolean changed=ai.custom(value);
        if(ai.custom().isEmpty()){update(changed?getString(R.string.custom_instructions_cleared):null);return;}
        boolean connected=service!=null&&service.ready();
        if(connected&&ai.needsCheck())service.checkCustomInstructions();
        update(getString(connected?R.string.custom_instructions_saved:R.string.custom_instructions_saved_offline));
    }

    private void stopScan() {
        if(scanner!=null&&scanCallback!=null)scanner.stopScan(scanCallback);
        // A second Find restarts the six seconds: the first one's timer must not end it early.
        if(scanTimeout!=null)main.removeCallbacks(scanTimeout);
        scanner=null;scanCallback=null;scanTimeout=null;
    }
    private void scan() {
        BluetoothAdapter adapter=getSystemService(BluetoothManager.class).getAdapter();
        if(adapter==null||!adapter.isEnabled()){update(getString(R.string.bluetooth_off));return;}
        stopScan();Map<String,String> found=new LinkedHashMap<>();scanner=adapter.getBluetoothLeScanner();
        scanCallback=new ScanCallback(){
            @Override public void onScanResult(int callbackType,ScanResult result) {
                ScanRecord record=result.getScanRecord();if(record==null)return;
                String name=record.getDeviceName();byte[] manufacturer=record.getManufacturerSpecificData(0x08aa);
                if((name!=null&&name.startsWith("OsmoPocket3"))||(manufacturer!=null&&manufacturer.length>=2&&manufacturer[0]==0x20&&manufacturer[1]==0))
                    found.put(result.getDevice().getAddress(),name==null?"Pocket 3":name);
            }
            @Override public void onScanFailed(int error){update(getString(R.string.scan_failed,error));stopScan();}
        };
        scanner.startScan(scanCallback);update(getString(R.string.scanning));
        scanTimeout=()->{
            stopScan();
            if(found.isEmpty()){update(getString(R.string.no_pocket));return;}
            List<String> addresses=new ArrayList<>(found.keySet()),labels=new ArrayList<>();
            for(String item:addresses)labels.add(found.get(item)+" · "+item);
            new AlertDialog.Builder(this).setTitle(R.string.select_pocket_title).setItems(labels.toArray(new String[0]),(dialog,index)->screen.address.setText(addresses.get(index))).show();
            update(getString(R.string.select_pocket_status));
        };
        main.postDelayed(scanTimeout,6000);
    }
}
