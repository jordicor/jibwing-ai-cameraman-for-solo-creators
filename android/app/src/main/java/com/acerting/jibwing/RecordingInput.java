package com.acerting.jibwing;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.*;
import android.os.SystemClock;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** A bounded phone-microphone measurement using Android's explicit VOICE_RECOGNITION source. */
@SuppressLint("MissingPermission")
final class RecordingInput implements AutoCloseable {
    private final int rate;
    private final BiConsumer<RecordingInput,byte[]> send;
    private final Consumer<Exception> fail;
    private final Object stateLock=new Object();
    private AudioRecord recorder;
    private AudioManager.AudioRecordingCallback changes;
    private AudioRecordingConfiguration configuration;
    private int generation;
    private volatile boolean closed;
    private Thread capture;

    RecordingInput(Context context,int rate,BiConsumer<RecordingInput,byte[]> send,Consumer<Exception> fail) throws Exception {
        this.rate=rate;this.send=send;this.fail=fail;
        try {
            AudioManager manager=context.getSystemService(AudioManager.class);
            AudioDeviceInfo phone=null;
            for(AudioDeviceInfo device:manager.getDevices(AudioManager.GET_DEVICES_INPUTS))
                if(device.getType()==AudioDeviceInfo.TYPE_BUILTIN_MIC){phone=device;break;}
            if(phone==null)throw new IllegalStateException("No built-in phone microphone is available");
            int minimum=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(minimum<=0)throw new IllegalStateException("The phone does not support the measurement audio format");
            recorder=new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(Math.max(minimum*2,rate/5)).build();
            if(recorder.getState()!=AudioRecord.STATE_INITIALIZED||!recorder.setPreferredDevice(phone))
                throw new IllegalStateException("Android refused the phone measurement microphone");
            int session=recorder.getAudioSessionId();
            changes=new AudioManager.AudioRecordingCallback(){
                @Override public void onRecordingConfigChanged(List<AudioRecordingConfiguration> values) {
                    for(AudioRecordingConfiguration value:values)if(value.getClientAudioSessionId()==session)observe(value);
                }
            };
            recorder.registerAudioRecordingCallback(Runnable::run,changes);
            recorder.startRecording();
            byte[] first=new byte[rate*2/50];
            long deadline=SystemClock.elapsedRealtime()+2000;
            int read=0;
            while(read==0&&SystemClock.elapsedRealtime()<deadline) {
                read=recorder.read(first,0,first.length,AudioRecord.READ_NON_BLOCKING);
                if(read==0)Thread.sleep(10);
            }
            if(read<=0)throw new IllegalStateException("The phone measurement microphone did not deliver audio");
            snapshot();
        }catch(Exception error){try{close();}catch(Exception cleanup){error.addSuppressed(cleanup);}throw error;}
    }
    private void observe(AudioRecordingConfiguration value) {
        synchronized(stateLock){if(!value.equals(configuration)){configuration=value;generation++;}}
    }
    Map<String,Object> snapshot() {
        synchronized(stateLock) {
            if(closed)throw new IllegalStateException("The phone measurement microphone is closed");
            AudioRecordingConfiguration value=recorder.getActiveRecordingConfiguration();
            AudioDeviceInfo device=recorder.getRoutedDevice();
            if(value==null||device==null||value.isClientSilenced()||device.getType()!=AudioDeviceInfo.TYPE_BUILTIN_MIC
                ||value.getClientAudioSource()!=MediaRecorder.AudioSource.VOICE_RECOGNITION)
                throw new IllegalStateException("Android did not confirm the requested phone measurement input");
            observe(value);
            return Map.of("kind","phone","device_id",device.getId(),"generation",generation,"sample_rate_hz",rate,
                "device_sample_rate_hz",value.getFormat().getSampleRate(),"source","voice_recognition","echo_cancellation_enabled",false,
                "effective_source",sourceName(value.getAudioSource()),"client_effects",effectTypes(value.getClientEffects()),"device_effects",effectTypes(value.getEffects()));
        }
    }
    static String sourceName(int source) {
        return switch(source) {
            case MediaRecorder.AudioSource.VOICE_RECOGNITION->"voice_recognition";
            case MediaRecorder.AudioSource.VOICE_COMMUNICATION->"voice_communication";
            case MediaRecorder.AudioSource.UNPROCESSED->"unprocessed";
            case MediaRecorder.AudioSource.MIC->"mic";
            default->"other_"+source;
        };
    }
    static List<String> effectTypes(List<android.media.audiofx.AudioEffect.Descriptor> effects) {
        List<String> result=new java.util.ArrayList<>();
        for(android.media.audiofx.AudioEffect.Descriptor effect:effects) {
            java.util.UUID type=effect.type;
            result.add(type.equals(android.media.audiofx.AudioEffect.EFFECT_TYPE_AEC)?"aec":
                type.equals(android.media.audiofx.AudioEffect.EFFECT_TYPE_AGC)?"agc":
                type.equals(android.media.audiofx.AudioEffect.EFFECT_TYPE_NS)?"noise_suppression":type.toString());
        }
        java.util.Collections.sort(result);return result;
    }
    void start() {
        if(closed)throw new IllegalStateException("The phone measurement microphone is closed");
        long deadline=SystemClock.elapsedRealtime()+80000;
        capture=new Thread(()->{
            try {
                byte[] pcm=new byte[rate*2/50];
                while(!closed) {
                    if(SystemClock.elapsedRealtime()>deadline)throw new IllegalStateException("The audio check exceeded its 80-second capture limit");
                    int read=recorder.read(pcm,0,pcm.length,AudioRecord.READ_BLOCKING);
                    if(read<=0){if(closed)return;throw new IllegalStateException("The phone measurement microphone failed ("+read+")");}
                    byte[] packet=new byte[read+1];packet[0]=1;System.arraycopy(pcm,0,packet,1,read);send.accept(this,packet);
                }
            }catch(Exception error){if(!closed)fail.accept(error);}
        },"Companion-audio-check");
        capture.start();
    }
    @Override public void close() throws Exception {
        if(closed)return;closed=true;
        Exception failure=null;
        try {
            try{if(recorder!=null&&changes!=null)recorder.unregisterAudioRecordingCallback(changes);}
                catch(Exception error){failure=error;}
            try{if(recorder!=null&&recorder.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)recorder.stop();}
                catch(Exception error){if(failure==null)failure=error;else failure.addSuppressed(error);}
            try{if(capture!=null)capture.join(1500);}
                catch(InterruptedException error){Thread.currentThread().interrupt();if(failure==null)failure=error;else failure.addSuppressed(error);}
        } finally {
            try{if(recorder!=null)recorder.release();}
                catch(Exception error){if(failure==null)failure=error;else failure.addSuppressed(error);}
        }
        if(capture!=null&&capture.isAlive()) {
            Exception error=new IllegalStateException("The phone measurement microphone did not stop");
            if(failure==null)failure=error;else failure.addSuppressed(error);
        }
        if(failure!=null)throw failure;
    }
}
