package com.acerting.jibwing;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Owns the audio of a voice while Android prepares its route and microphone. */
final class VoiceAudio<T extends AutoCloseable> {
    private Object request;
    private T active;

    synchronized void request() { request = new Object(); }
    synchronized T current() { return active; }

    synchronized T cancel() {
        request = null;
        T previous = active;
        active = null;
        return previous;
    }

    void open(Callable<T> prepare, Consumer<T> start) throws Exception {
        Object attempt;
        synchronized (this) {
            attempt = request;
            if (attempt == null) return;
        }
        // Preparing the device can block. End must be able to cancel during that time.
        T prepared = prepare.call();
        synchronized (this) {
            if (request == attempt) {
                active = prepared;
                start.accept(prepared);
                return;
            }
        }
        prepared.close();
    }
}
