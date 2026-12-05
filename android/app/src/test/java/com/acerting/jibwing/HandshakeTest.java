package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;

public class HandshakeTest {
    @Test public void matchingVersionsAreAccepted() {
        Handshake.require(BuildConfig.PROTOCOL_VERSION);
        Handshake.require((long) BuildConfig.PROTOCOL_VERSION);
    }
    @Test public void missingOldAndMalformedVersionsFailClearly() {
        for (Object version : new Object[]{null, 1, 2, 999, true, "2", 2.0}) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> Handshake.require(version));
            assertTrue(error.getMessage().contains("Protocol mismatch"));
        }
    }
}
