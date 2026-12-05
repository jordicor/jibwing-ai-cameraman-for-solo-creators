package com.acerting.jibwing;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public final class UploadBacklogTest {
    @Test public void aPictureSpikeDrainsWithoutEndingTheVoice() {
        List<String> reports = new ArrayList<>();
        UploadBacklog backlog = new UploadBacklog(reports::add);
        backlog.check(1000, 0);
        // A 300 KB picture ahead of the microphone audio, uploaded within two seconds.
        backlog.check(330000, 100);
        backlog.check(250000, 1100);
        backlog.check(150000, 2000);
        backlog.check(4000, 2200);
        assertEquals(List.of("Upload backlog peaked at 330000 bytes and cleared after 2100 ms"), reports);
    }

    @Test public void aStalledUplinkEndsTheVoiceAfterThreeSeconds() {
        UploadBacklog backlog = new UploadBacklog(line -> {});
        backlog.check(130000, 0);
        backlog.check(160000, 3000);
        IllegalStateException stalled = assertThrows(IllegalStateException.class, () -> backlog.check(190000, 3001));
        assertTrue(stalled.getMessage().contains("cannot keep up"));
    }
}
