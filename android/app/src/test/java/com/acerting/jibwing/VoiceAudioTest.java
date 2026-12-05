package com.acerting.jibwing;

import static org.junit.Assert.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public final class VoiceAudioTest {
    private static final class Device implements AutoCloseable {
        boolean started, closed;
        void start() { started = true; }
        @Override public void close() { closed = true; }
    }

    @Test public void endingBeforeConfigurationSkipsAudioPreparation() throws Exception {
        VoiceAudio<Device> audio = new VoiceAudio<>();
        audio.request();
        assertNull(audio.cancel());
        audio.open(() -> { throw new AssertionError("A canceled voice prepared a microphone"); }, Device::start);
    }

    @Test public void endingDuringPreparationCannotStartTheOldMicrophone() throws Exception {
        VoiceAudio<Device> audio = new VoiceAudio<>();
        Device first = new Device(), second = new Device();
        CountDownLatch preparing = new CountDownLatch(1), finish = new CountDownLatch(1);
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            audio.request();
            Future<?> opening = worker.submit(() -> {
                audio.open(() -> {
                    preparing.countDown();
                    if (!finish.await(5, TimeUnit.SECONDS)) throw new AssertionError("Preparation timed out");
                    return first;
                }, Device::start);
                return null;
            });
            assertTrue(preparing.await(5, TimeUnit.SECONDS));
            assertNull(audio.cancel());
            audio.request();
            finish.countDown();
            opening.get(5, TimeUnit.SECONDS);
            assertTrue(first.closed);
            assertFalse(first.started);
            assertNull(audio.current());

            audio.open(() -> second, Device::start);
            assertTrue(second.started);
            assertSame(second, audio.current());
            assertSame(second, audio.cancel());
            assertNull(audio.cancel());
        } finally {
            finish.countDown();
            worker.shutdownNow();
        }
    }
}
