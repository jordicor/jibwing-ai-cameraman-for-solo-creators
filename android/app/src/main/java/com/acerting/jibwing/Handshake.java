package com.acerting.jibwing;

/** App/server compatibility, separate from the camera's native packet protocol. */
final class Handshake {
    static void require(Object version) {
        if (!(version instanceof Integer || version instanceof Long)
                || ((Number) version).longValue() != BuildConfig.PROTOCOL_VERSION) {
            throw new IllegalArgumentException("Protocol mismatch. Jibwing requires protocol "
                + BuildConfig.PROTOCOL_VERSION + ". Install matching APK and server releases and export a new pairing file.");
        }
    }
}
