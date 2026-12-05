package com.acerting.jibwing;

import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Physical input/output endpoints. Stable keys survive a Bluetooth reconnect; port IDs do not. */
final class AudioDevices {
    static String selected(Context context,boolean input) {
        String key=context.getSharedPreferences("audio",Context.MODE_PRIVATE).getString(input?"input":"output",null);
        return key==null?initial(context.getSystemService(AudioManager.class),input):key;
    }
    static void save(Context context,String input,String output) {
        context.getSharedPreferences("audio",Context.MODE_PRIVATE).edit().putString("input",input).putString("output",output).apply();
    }
    /** The chosen device's name; null when it is gone. */
    static String selectedLabel(Context context,boolean input) {
        try{return label(context,find(context.getSystemService(AudioManager.class),selected(context,input),input));}
        catch(IllegalArgumentException missing){return null;}
    }
    private static final Set<Integer> INPUTS=Set.of(AudioDeviceInfo.TYPE_BUILTIN_MIC,AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_ACCESSORY,AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_LINE_ANALOG);
    private static final Set<Integer> OUTPUTS=Set.of(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_LINE_ANALOG,AudioDeviceInfo.TYPE_HDMI,AudioDeviceInfo.TYPE_HDMI_ARC,AudioDeviceInfo.TYPE_HDMI_EARC);

    static List<AudioDeviceInfo> list(AudioManager manager,boolean input) {
        List<AudioDeviceInfo> result=new ArrayList<>();
        for(AudioDeviceInfo device:manager.getDevices(input?AudioManager.GET_DEVICES_INPUTS:AudioManager.GET_DEVICES_OUTPUTS))
            if((input?INPUTS:OUTPUTS).contains(device.getType()))result.add(device);
        return result;
    }
    static String key(AudioDeviceInfo device) {
        try {
            String identity=device.getType()+"|"+device.getAddress()+"|"+device.getProductName();
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
            StringBuilder result=new StringBuilder(device.isSource()?"input-":"output-");
            for(int i=0;i<8;i++)result.append(String.format(Locale.US,"%02x",hash[i]&255));
            return result.toString();
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    static AudioDeviceInfo find(AudioManager manager,String key,boolean input) {
        for(AudioDeviceInfo device:list(manager,input))if(key(device).equals(key))return device;
        throw new IllegalArgumentException("Selected "+(input?"microphone":"speaker")+" is disconnected; choose an available device");
    }
    static String initial(AudioManager manager,boolean input) {
        for(AudioDeviceInfo device:list(manager,input))
            if(device.getType()==(input?AudioDeviceInfo.TYPE_BUILTIN_MIC:AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))return key(device);
        throw new IllegalStateException("The phone's built-in "+(input?"microphone":"speaker")+" is unavailable");
    }
    static boolean bluetoothVoice(AudioDeviceInfo device) {
        return device.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_SCO||device.getType()==AudioDeviceInfo.TYPE_BLE_HEADSET;
    }
    static boolean headsetMicrophone(int type) {
        return type==AudioDeviceInfo.TYPE_BLUETOOTH_SCO||type==AudioDeviceInfo.TYPE_BLE_HEADSET
            ||type==AudioDeviceInfo.TYPE_WIRED_HEADSET||type==AudioDeviceInfo.TYPE_USB_HEADSET;
    }
    static boolean headsetBluetoothClass(int deviceClass) {
        return deviceClass==android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET
            ||deviceClass==android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES;
    }
    static boolean headset(Context context,AudioDeviceInfo device,boolean input) {
        int type=device.getType();
        if(type==AudioDeviceInfo.TYPE_BLUETOOTH_SCO||(!input&&type==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)) {
            // SCO/A2DP alone can also mean a car or a shared speaker, not personal headphones.
            android.bluetooth.BluetoothManager bluetooth=context.getSystemService(android.bluetooth.BluetoothManager.class);
            android.bluetooth.BluetoothClass category=bluetooth.getAdapter().getRemoteDevice(device.getAddress()).getBluetoothClass();
            return category!=null&&headsetBluetoothClass(category.getDeviceClass());
        }
        return headsetMicrophone(type)||(!input&&type==AudioDeviceInfo.TYPE_WIRED_HEADPHONES);
    }
    static AudioDeviceInfo communication(AudioManager manager,AudioDeviceInfo input,AudioDeviceInfo output) {
        List<AudioDeviceInfo> available=manager.getAvailableCommunicationDevices();
        if(bluetoothVoice(input)) {
            for(AudioDeviceInfo device:available)
                if(device.getType()==input.getType()&&device.getAddress().equals(input.getAddress()))return device;
            throw new IllegalStateException("The selected Bluetooth microphone has no available communication link");
        }
        for(AudioDeviceInfo device:available)if(device.getId()==output.getId())return device;
        // A media-only output still needs a communication session for the independent microphone and its AEC.
        for(AudioDeviceInfo device:available)if(device.getType()==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)return device;
        throw new IllegalStateException("No communication device is available for this microphone");
    }
    static int usage(AudioDeviceInfo output) {
        return output.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP||output.getType()==AudioDeviceInfo.TYPE_BLE_SPEAKER
            ?AudioAttributes.USAGE_MEDIA:AudioAttributes.USAGE_VOICE_COMMUNICATION;
    }
    static String kind(int type) {
        return switch(type) {
            case AudioDeviceInfo.TYPE_BUILTIN_MIC -> "phone_microphone";
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "phone_speaker";
            case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "earpiece";
            case AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "bluetooth_communication";
            case AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_USB_HEADSET -> "headset";
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLE_SPEAKER -> "bluetooth_media";
            case AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_ACCESSORY -> "usb_audio";
            default -> "external_audio";
        };
    }
    static boolean personal(int type) {
        return type==AudioDeviceInfo.TYPE_BUILTIN_EARPIECE||type==AudioDeviceInfo.TYPE_BLE_HEADSET
            ||type==AudioDeviceInfo.TYPE_WIRED_HEADSET||type==AudioDeviceInfo.TYPE_WIRED_HEADPHONES||type==AudioDeviceInfo.TYPE_USB_HEADSET;
    }
    /** The device as the screen names it, also for the AI. */
    static String label(Context context,AudioDeviceInfo device) {
        boolean source=device.isSource();
        return switch(device.getType()) {
            case AudioDeviceInfo.TYPE_BUILTIN_MIC -> context.getString(R.string.audio_phone_mic)+(device.getAddress().isEmpty()?"":" ("+device.getAddress()+")");
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> context.getString(R.string.audio_phone_speaker);
            case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> context.getString(R.string.audio_phone_earpiece);
            default -> context.getString(switch(device.getType()) {
                case AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> source?R.string.audio_call_mic:R.string.audio_call_speaker;
                case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> source?R.string.audio_media_mic:R.string.audio_media_speaker;
                case AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_BLE_SPEAKER -> source?R.string.audio_le_mic:R.string.audio_le_speaker;
                default -> source?R.string.audio_mic:R.string.audio_speaker;
            },device.getProductName());
        };
    }
    static Map<String,Object> describe(Context context,AudioDeviceInfo device) {
        if(device==null)throw new IllegalStateException("Android has not confirmed an audio device");
        return Map.of("key",key(device),"name",label(context,device),"kind",kind(device.getType()),"device_id",device.getId(),
            "personal_output",device.isSink()&&personal(device.getType()));
    }
    static List<Map<String,Object>> describe(Context context,AudioManager manager,boolean input) {
        List<Map<String,Object>> result=new ArrayList<>();for(AudioDeviceInfo device:list(manager,input))result.add(describe(context,device));return result;
    }
}
