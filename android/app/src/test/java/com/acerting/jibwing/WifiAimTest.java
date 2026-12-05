package com.acerting.jibwing;

import static org.junit.Assert.*;
import org.junit.Test;

public final class WifiAimTest {
    /** A 49-byte 04/05 report as the Pocket sends it: pan at byte 4, the negated tilt at byte 20, tenths of a degree. */
    private static byte[] report(int panTenths, int tiltTenths) {
        byte[] data = new byte[49];
        data[4] = (byte) panTenths; data[5] = (byte) (panTenths >> 8);
        data[20] = (byte) -tiltTenths; data[21] = (byte) (-tiltTenths >> 8);
        return data;
    }

    @Test public void theGimbalReportReadsPanAndTiltInDegrees() {
        assertArrayEquals(new double[]{-48.1, 0.3}, Protocol.attitude(report(-481, 3)), 1e-9);
        assertArrayEquals(new double[]{89.6, 109.9}, Protocol.attitude(report(896, 1099)), 1e-9);
        assertArrayEquals(new double[]{0, -54.9}, Protocol.attitude(report(0, -549)), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> Protocol.attitude(new byte[21]));
    }

    @Test public void aPanPast180ToTheRightIsUnwrapped() {
        // Measured: the right stop at 225.1 degrees came as -134.9; -180 itself is 180.
        assertEquals(225.1, Protocol.attitude(report(-1349, 0))[0], 1e-9);
        assertEquals(180.0, Protocol.attitude(report(-1800, 0))[0], 1e-9);
        assertEquals(179.9, Protocol.attitude(report(1799, 0))[0], 1e-9);
    }

    @Test public void anAimSlowsDownOverItsLastStretchButNeverStalls() {
        assertEquals(1, PocketLink.aimStick(150), 1e-9);
        assertEquals(-1, PocketLink.aimStick(-30), 1e-9);
        assertEquals(-2 / 3.0, PocketLink.aimStick(-20), 1e-9);
        assertEquals(1 / 3.0, PocketLink.aimStick(10), 1e-9);
        assertEquals(-.06, PocketLink.aimStick(-.5), 1e-9);
    }
}
