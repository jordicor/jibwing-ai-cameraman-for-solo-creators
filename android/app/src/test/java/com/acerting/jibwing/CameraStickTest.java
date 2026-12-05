package com.acerting.jibwing;

import static org.junit.Assert.*;
import org.junit.Test;

public final class CameraStickTest {
    @Test public void aRestingThumbDoesNotDriftAndFullDeflectionIsFullSpeed() {
        assertEquals(0, CameraStick.rate(.1f), 0);
        assertEquals(0, CameraStick.rate(-.15f), 0);
        assertEquals(1, CameraStick.rate(1f), 1e-6);
        assertEquals(-1, CameraStick.rate(-1f), 1e-6);
    }

    @Test public void halfwayTurnsSlowlyForFineFraming() {
        double half = CameraStick.rate(.575f);  // halfway between the dead zone and the edge
        assertEquals(.25, half, 1e-3);
        assertTrue(CameraStick.rate(-.575f) < 0);
    }
}
