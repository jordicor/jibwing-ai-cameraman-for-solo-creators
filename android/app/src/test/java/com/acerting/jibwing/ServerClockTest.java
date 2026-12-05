package com.acerting.jibwing;

import static org.junit.Assert.*;

import org.junit.Test;

public final class ServerClockTest {
    @Test public void wallClocksSecondsApartDoNotExpireCommands() {
        // The phone's clock reads 3,600,000 ms more than the server's, and messages take 80 to 900 ms.
        ServerClock clock=new ServerClock();
        long offset=-3_600_000;
        clock.observe(10_000,10_000-offset+900);
        clock.observe(11_000,11_000-offset+80);
        clock.observe(12_000,12_000-offset+400);
        // The estimate keeps the fastest transit: at most 80 ms behind the server, never ahead of it.
        long serverNow=12_500;
        long seen=clock.now(serverNow-offset);
        assertTrue(seen<=serverNow);
        assertTrue(serverNow-seen<=81);
        // A command stamped with a two-second deadline is late only once two seconds have passed on the server.
        assertTrue(12_000+2000-clock.now(12_000-offset+1500)>0);
        assertTrue(12_000+2000-clock.now(12_000-offset+2200)<=0);
    }

    @Test public void estimateFollowsClocksDriftingApartAndNeedsAFirstSample() {
        ServerClock clock=new ServerClock();
        assertThrows(IllegalStateException.class,()->clock.now(0));
        clock.observe(0,0);
        // An hour later the phone's crystal ran 50 ppm fast: samples now read 180 ms lower.
        clock.observe(3_600_000,3_600_000+180);
        assertTrue(clock.now(3_600_000+180)<=3_600_000);
    }
}
