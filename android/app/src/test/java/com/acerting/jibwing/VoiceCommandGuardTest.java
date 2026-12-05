package com.acerting.jibwing;

import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class VoiceCommandGuardTest {
    private static Map<String,Object> state(long revision) {
        return Map.of("session","12345678-1234-1234-1234-123456789012","route_revision",revision,
            "input",Map.of("key","input-0000000000000001"),"output",Map.of("key","output-0000000000000002"));
    }
    @Test public void expiryAndRoundTripRouteChangesAreCheckedAtTheWrite() {
        VoiceCommandGuard guard=new VoiceCommandGuard(VoiceCommandGuard.identity(state(0)),100L);
        guard.require(state(0),99);
        assertThrows(IllegalStateException.class,()->guard.require(state(0),100));
        assertThrows(IllegalStateException.class,()->guard.require(state(2),99));
    }
    @Test public void fractionalRevisionsAndExpiriesAreRefused() {
        List<Object> route=VoiceCommandGuard.identity(state(0));
        assertThrows(IllegalArgumentException.class,()->new VoiceCommandGuard(route,100.5));
        assertThrows(IllegalArgumentException.class,()->new VoiceCommandGuard(List.of(route.get(0),route.get(1),route.get(2),0.5),100L));
    }
}
