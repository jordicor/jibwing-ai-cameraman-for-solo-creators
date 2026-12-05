package com.acerting.jibwing;

import android.media.AudioDeviceInfo;
import org.junit.Test;
import static org.junit.Assert.*;

public class HeadsetMicrophoneTest {
    @Test public void bluetoothTransportAloneDoesNotMakeASpeakerPersonal() {
        assertTrue(AudioDevices.headsetBluetoothClass(android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET));
        assertTrue(AudioDevices.headsetBluetoothClass(android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES));
        assertFalse(AudioDevices.headsetBluetoothClass(android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO));
        assertFalse(AudioDevices.headsetBluetoothClass(android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER));
    }
    @Test public void onlyHeadsetRecordingDevicesAuthorizeVoiceSelectedObjects() {
        for(int type:new int[]{AudioDeviceInfo.TYPE_BLUETOOTH_SCO,AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_USB_HEADSET})
            assertTrue(AudioDevices.headsetMicrophone(type));
        // Connected headphones with no recording input, the phone mic, and an unidentified
        // external microphone cannot establish that commands came through the paired headset.
        for(int type:new int[]{AudioDeviceInfo.TYPE_BUILTIN_MIC,AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_BUILTIN_SPEAKER})
            assertFalse(AudioDevices.headsetMicrophone(type));
    }
}
