package com.acerting.jibwing;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public final class BrainsTest {
    private static Gateway.Brain brain(String id) {
        return new Gateway.Brain(id, "ElevenLabs Agent", "Claude", id, id, "ElevenLabs agent", true, false);
    }

    @Test public void thePickStaysWhileTheServerOffersIt() {
        List<Gateway.Brain> offered = List.of(brain("gemini"), brain("claude-opus-5-5"));
        assertEquals("claude-opus-5-5", Brains.chosen(offered, "claude-opus-5-5").id);
        // Nothing picked yet: the server's own first choice.
        assertEquals("gemini", Brains.chosen(offered, "").id);
    }

    @Test public void aPickNoLongerOfferedIsNeverSwappedForAnother() {
        assertNull(Brains.chosen(List.of(brain("gemini"), brain("claude-opus-5-5")), "claude-opus-5"));
        assertNull(Brains.chosen(List.of(), "gemini"));
        assertNull(Brains.chosen(List.of(), ""));
    }
}
