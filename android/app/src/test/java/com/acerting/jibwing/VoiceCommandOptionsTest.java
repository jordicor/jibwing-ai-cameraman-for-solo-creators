package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;

public class VoiceCommandOptionsTest {
    @Test public void durationChoicesRoundTripAndRejectUnsupportedValues() {
        assertArrayEquals(new int[]{0,300,600,900,1800,3600},VoiceCommandOptions.SECONDS);
        for(int i=0;i<VoiceCommandOptions.SECONDS.length;i++)assertEquals(i,VoiceCommandOptions.index(VoiceCommandOptions.SECONDS[i]));
        assertThrows(IllegalArgumentException.class,()->VoiceCommandOptions.index(60));
        assertThrows(IllegalArgumentException.class,()->VoiceCommandOptions.index(-1));
    }
}
