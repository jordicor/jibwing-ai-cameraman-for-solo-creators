package com.acerting.jibwing;

/**
 * The server's monotonic clock as seen from this phone, learned from the send time each camera request carries.
 * Wall clocks of a computer and a phone can disagree by seconds; this needs neither. Every sample is the true
 * offset minus that message's transit, so the largest one is the closest: the estimate never runs ahead of the
 * server, and a command is refused only when it is really late. It may fall slowly, so it follows two crystal
 * clocks drifting apart over a long session.
 */
final class ServerClock {
    // Tens of ppm separate two crystal clocks; falling at 200 ppm follows them with room to spare.
    private static final double DRIFT_ALLOWANCE = 2e-4;
    private boolean known;
    private double offset;
    private long observedAt;

    /** A message the server stamped with {@code sentMs} on its clock arrived at {@code nowMs} on this phone's. */
    synchronized void observe(long sentMs, long nowMs) {
        double sample = sentMs - (double) nowMs;
        offset = known ? Math.max(sample, offset - (nowMs - observedAt) * DRIFT_ALLOWANCE) : sample;
        known = true;
        observedAt = nowMs;
    }

    /** The server's clock now, at most the shortest transit seen behind the real one. */
    synchronized long now(long nowMs) {
        if (!known) throw new IllegalStateException("The server clock is not known yet");
        return nowMs + (long) Math.floor(offset);
    }
}
