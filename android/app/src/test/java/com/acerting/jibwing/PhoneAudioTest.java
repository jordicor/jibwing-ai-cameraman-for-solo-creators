package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;
import android.media.AudioDeviceInfo;

public class PhoneAudioTest {
    @Test public void sharedBluetoothTransportsDoNotEstablishPrivacy() {
        assertFalse(AudioDevices.personal(AudioDeviceInfo.TYPE_BLUETOOTH_SCO));
        assertFalse(AudioDevices.personal(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP));
        assertFalse(AudioDevices.personal(AudioDeviceInfo.TYPE_BLE_SPEAKER));
        assertFalse(AudioDevices.personal(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER));
        assertTrue(AudioDevices.personal(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE));
        assertTrue(AudioDevices.personal(AudioDeviceInfo.TYPE_BLE_HEADSET));
        assertTrue(AudioDevices.personal(AudioDeviceInfo.TYPE_WIRED_HEADPHONES));
    }
}
