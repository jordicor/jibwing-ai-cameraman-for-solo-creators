package com.acerting.jibwing;

import java.util.List;
import java.util.Map;

/** A one-request permission, checked against the phone's monotonic clock before writing. */
final class VoiceCommandGuard {
    private final List<Object> audio;
    private final long expiresNs;

    VoiceCommandGuard(List<?> audio,Object expiresNs) {
        if(audio.size()!=4||!(audio.get(0) instanceof String)||!((String)audio.get(0)).matches("[0-9a-f-]{36}")
            ||!(audio.get(1) instanceof String)||!((String)audio.get(1)).matches("input-[0-9a-f]{16}")
            ||!(audio.get(2) instanceof String)||!((String)audio.get(2)).matches("output-[0-9a-f]{16}")
            ||!integer(audio.get(3))||((Number)audio.get(3)).longValue()<0||((Number)audio.get(3)).longValue()>0xffffffffL
            ||!integer(expiresNs)||((Number)expiresNs).longValue()<=0)
            throw new IllegalArgumentException("Invalid voice command route or expiry");
        this.audio=List.of(audio.get(0),audio.get(1),audio.get(2),((Number)audio.get(3)).longValue());
        this.expiresNs=((Number)expiresNs).longValue();
    }
    private static boolean integer(Object value){return value instanceof Long||value instanceof Integer;}
    static List<Object> identity(Map<String,Object> state) {
        return List.of(state.get("session"),((Map<?,?>)state.get("input")).get("key"),
            ((Map<?,?>)state.get("output")).get("key"),((Number)state.get("route_revision")).longValue());
    }
    void require(Map<String,Object> state,long nowNs) {
        if(nowNs>=expiresNs)throw new IllegalStateException("The voice command expired before the camera write; request a new command");
        if(!audio.equals(identity(state)))
            throw new IllegalStateException("The audio route changed before the camera write; request a new command");
    }
}
