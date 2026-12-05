package com.acerting.jibwing;

import java.util.function.Consumer;

/**
 * Whether the uplink keeps up with voice audio. A Pocket picture (some hundreds of KB) fills the send queue for
 * the second or two it takes to upload; a stalled link keeps it full. Only a queue that stays above the limit
 * for {@link #STALL_MS} ends the voice. Each spike is reported when it clears, to compare networks.
 */
final class UploadBacklog {
    // About four seconds of 16 kHz microphone audio.
    static final long LIMIT = 128000;
    static final long STALL_MS = 3000;
    private final Consumer<String> report;
    private long overSince = -1, peak;

    UploadBacklog(Consumer<String> report) { this.report = report; }

    /** {@code queued}: bytes waiting in the socket now; throws when the uplink has been stalled too long. */
    synchronized void check(long queued, long nowMs) {
        if (queued <= LIMIT) {
            if (overSince >= 0) report.accept("Upload backlog peaked at " + peak + " bytes and cleared after " + (nowMs - overSince) + " ms");
            overSince = -1;
            peak = 0;
            return;
        }
        if (overSince < 0) overSince = nowMs;
        peak = Math.max(peak, queued);
        if (nowMs - overSince > STALL_MS)
            throw new IllegalStateException("The upload cannot keep up with voice audio (" + peak + " bytes waiting for " + (nowMs - overSince) + " ms)");
    }
}
