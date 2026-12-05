package com.acerting.jibwing;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public final class UsbDropsTest {
    private static final long MINUTE = 60_000L;

    @Test public void aSecondDropWithinTheHourIsUnstable() {
        List<Long> first = UsbDrops.record(List.of(), 10 * MINUTE);
        assertFalse(UsbDrops.unstable(first));
        assertTrue(UsbDrops.unstable(UsbDrops.record(first, 50 * MINUTE)));
    }

    @Test public void dropsOlderThanAnHourAreForgotten() {
        List<Long> drops = UsbDrops.record(List.of(0L, 5 * MINUTE), 64 * MINUTE);
        assertEquals(List.of(5 * MINUTE, 64 * MINUTE), drops);
        assertEquals(List.of(70 * MINUTE), UsbDrops.record(List.of(0L, 5 * MINUTE), 70 * MINUTE));
        // A time after now (the clock moved back) is not a recent drop.
        assertEquals(List.of(MINUTE), UsbDrops.record(List.of(2 * MINUTE), MINUTE));
    }

    @Test public void theStoredListRoundTrips() {
        List<Long> drops = List.of(1L, 1_764_000_000_000L);
        assertEquals(drops, UsbDrops.decode(UsbDrops.encode(drops)));
        assertEquals(List.of(), UsbDrops.decode(""));
    }
}
