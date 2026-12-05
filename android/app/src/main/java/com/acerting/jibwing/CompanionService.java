package com.acerting.jibwing;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.*;
import java.util.function.Consumer;
import org.json.JSONObject;

/** Visible foreground ownership keeps the companion alive when the phone screen is locked. */
public final class CompanionService extends Service {
    private static final String CHANNEL="jibwing";
    private static volatile String lastStatus="";
    // Published while no screen watched (main thread only): the next screen shows it instead of its own message.
    private static boolean unseen;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LocalBinder binder=new LocalBinder();
    private Gateway gateway;private PowerManager.WakeLock wakeLock;
    private String status=lastStatus;private Consumer<String> observer;
    public final class LocalBinder extends Binder {CompanionService service(){return CompanionService.this;}}
    @Override public IBinder onBind(Intent intent){return binder;}
    /** A live session's status, or one the screen missed; null keeps the screen's own message, such as an import result. */
    String news(){if(!active()&&!unseen)return null;unseen=false;return status;}
    void observe(Consumer<String> listener){observer=listener;}
    private void publish(String text){main.post(()->{status=text;lastStatus=text;if(observer!=null)observer.accept(text);else unseen=true;});}
    /** Redraws the screen and keeps its message: a new status arrives through publish, so a message the screen
     *  showed itself (a saved setting) is not replaced by an older status. */
    private void refresh(){main.post(()->{if(observer!=null)observer.accept(null);});}
    boolean active(){return gateway!=null;}
    boolean ready(){return gateway!=null&&gateway.ready();}
    boolean controlsReady(){return gateway!=null&&gateway.controlsReady();}
    boolean talking(){return gateway!=null&&gateway.talking();}
    boolean canRecord(){return gateway!=null&&gateway.canRecord();}
    boolean usb(){return gateway!=null&&gateway.usb();}
    byte[] preview(){return gateway==null?null:gateway.preview();}
    void showPreview(boolean visible){if(gateway!=null)gateway.showPreview(visible);}
    byte[] suggestion(){return gateway==null?null:gateway.suggestion();}
    void dismissSuggestion(){if(gateway!=null)gateway.dismissSuggestion();}
    JSONObject cameraState(){return gateway==null?null:gateway.cameraState();}
    String voicePhase(){return gateway==null?"off":gateway.voicePhase();}
    String companionName(){return gateway==null?"":gateway.companionName();}
    double maxMinutes(){return gateway==null?0:gateway.maxMinutes();}
    boolean cameraLate(){return gateway!=null&&gateway.cameraLate();}
    java.util.List<Gateway.Brain> brains(){return gateway==null?java.util.List.of():gateway.brains();}
    String brainId(){return gateway==null?"":gateway.brainId();}
    boolean vision(){return gateway!=null&&gateway.vision();}
    boolean pocketCoaching(){return gateway!=null&&gateway.pocketCoaching();}
    void stopVoice(){if(gateway!=null)gateway.stopVoice();}
    void talk(boolean vision,String brain,boolean coaching){if(gateway!=null)gateway.startTalking(vision,brain,coaching);}
    /** Custom instructions just saved: checked now while connected, else at the next connection. */
    void checkCustomInstructions(){if(gateway!=null)gateway.checkCustomInstructions();}
    void control(String command,JSONObject args){if(gateway!=null)gateway.control(command,args);}
    void steer(double pan,double tilt){if(gateway!=null)gateway.steer(pan,tilt);}
    void selectAudio(String key,boolean input){if(gateway!=null)gateway.selectAudio(key,input);}
    void disconnect(){if(gateway!=null)gateway.close(getString(R.string.disconnected_by_you));}

    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if(intent==null)return START_NOT_STICKY;
        if("stop".equals(intent.getAction())){disconnect();return START_NOT_STICKY;}
        if(gateway!=null){publish(getString(R.string.already_active));return START_NOT_STICKY;}
        NotificationManager notifications=getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(CHANNEL,"Jibwing",NotificationManager.IMPORTANCE_LOW));
        // Back to the screen already open, never a second one beside it.
        Intent screen=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open=PendingIntent.getActivity(this,0,screen,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,CompanionService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        Notification notification=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_videocam)
            .setContentTitle(getString(R.string.notification_title)).setContentText(getString(R.string.notification_text))
            .setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,getString(R.string.disconnect),stop).build()).build();
        boolean usb=intent.getBooleanExtra("usb",false);
        boolean phoneCameras=intent.getBooleanExtra("phoneCameras",false);
        int types=ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE|ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        if(usb||phoneCameras)types|=ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
        startForeground(1,notification,types);
        wakeLock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Jibwing:session");
        wakeLock.acquire(130*60*1000L);
        try {
            gateway=new Gateway(this,intent.getStringExtra("url"),intent.getStringExtra("token"),intent.getStringExtra("address"),
                intent.getBooleanExtra("cellular",true),usb,phoneCameras,this::publish,this::refresh,
                ()->main.post(()->{gateway=null;if(wakeLock!=null&&wakeLock.isHeld())wakeLock.release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();if(observer!=null)observer.accept(status);else unseen=true;}));
            gateway.showPreview(intent.getBooleanExtra("showPreview",true));gateway.start();
        }catch(Exception error){if(wakeLock.isHeld())wakeLock.release();publish(getString(R.string.could_not_connect,error.getMessage()));stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){if(gateway!=null)gateway.close(getString(R.string.service_stopped));if(wakeLock!=null&&wakeLock.isHeld())wakeLock.release();super.onDestroy();}
}
