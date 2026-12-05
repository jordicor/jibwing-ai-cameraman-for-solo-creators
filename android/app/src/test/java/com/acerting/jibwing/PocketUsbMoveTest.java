package com.acerting.jibwing;

import static org.junit.Assert.*;
import org.junit.Test;

public final class PocketUsbMoveTest {
    private static final int DEGREE = 3600;

    @Test public void aOneDegreeNudgeCannotSucceedWithoutMoving() {
        int start = 180 * DEGREE, target = 181 * DEGREE;
        assertFalse(PocketUsb.reached(start, target, start, 3));
        assertFalse(PocketUsb.reached(start, target, start + DEGREE / 2, 10));
        assertTrue(PocketUsb.reached(start, target, target - DEGREE / 4, 0));
    }

    @Test public void aLongTiltCanSettleShortOnlyNearItsTarget() {
        int target = -60 * DEGREE;
        assertFalse(PocketUsb.reached(0, target, -57 * DEGREE, 2));
        assertTrue(PocketUsb.reached(0, target, -57 * DEGREE, 3));
        assertFalse(PocketUsb.reached(0, target, -56 * DEGREE, 10));
        assertFalse(PocketUsb.reached(0, 4 * DEGREE, 2 * DEGREE, 10));
    }

    @Test public void aGimbalStillShortOfItsTargetMetItsStopOnlyAfterItHadTimeToStart() {
        // Still at first: on 2026-11-28 a 24 degree step once took over a second to start.
        assertFalse(PocketUsb.stalled(1200, 3));
        assertFalse(PocketUsb.stalled(2000, 2));
        assertTrue(PocketUsb.stalled(1800, 3));
    }

    @Test public void aStepThatNeverLeftItsStartIsIgnoredUnlessItAlreadyStoodAtTheStop() {
        int[] pan = {-35 * DEGREE, 215 * DEGREE};
        // Centered, a step left that never moved: the Pocket ignored it.
        assertTrue(PocketUsb.ignored(0, -24 * DEGREE, 0, pan));
        assertTrue(PocketUsb.ignored(0, 24 * DEGREE, DEGREE / 20, pan));
        // It moved a little and stopped: a stop, not an ignored target.
        assertFalse(PocketUsb.ignored(0, -24 * DEGREE, -DEGREE, pan));
        // Already at the left stop (it plants at -35.2): pushing on there is the stop answering.
        assertFalse(PocketUsb.ignored(-352 * DEGREE / 10, -59 * DEGREE, -352 * DEGREE / 10, pan));
        // At the left stop, a step right that never moved is ignored.
        assertTrue(PocketUsb.ignored(-35 * DEGREE, -11 * DEGREE, -35 * DEGREE, pan));
    }
}
