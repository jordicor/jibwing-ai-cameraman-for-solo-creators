package com.acerting.jibwing;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class UvcFramesTest {
    private static final byte[] JPEG = {(byte) 255, (byte) 216, 42, (byte) 255, (byte) 217};
    private static byte[] payload(int flags, byte[] bytes) {
        byte[] result = new byte[bytes.length + 2];
        result[0] = 2; result[1] = (byte) flags;
        System.arraycopy(bytes, 0, result, 2, bytes.length);
        return result;
    }

    private static final Runnable NONE_INCOMPLETE = () -> fail("No frame should be incomplete");

    @Test public void pocketFidTransitionsDeliverFramesWithoutEof() {
        List<byte[]> found = new ArrayList<>();
        UvcFrames frames = new UvcFrames(1843200, found::add, NONE_INCOMPLETE);
        frames.accept(new byte[]{9, 8, 7}, 3);
        byte[] first = payload(0x80, JPEG), second = payload(0x81, JPEG);
        frames.accept(first, first.length);
        assertTrue(found.isEmpty());
        frames.accept(second, second.length);
        assertEquals(1, found.size()); assertArrayEquals(JPEG, found.get(0));
    }

    @Test public void bulkChunksDoNotBecomeNewPayloadHeaders() {
        List<byte[]> found = new ArrayList<>();
        UvcFrames frames = new UvcFrames(1843200, found::add, NONE_INCOMPLETE);
        frames.accept(new byte[0], 0);
        byte[] large = new byte[20000]; Arrays.fill(large, (byte) 42);
        large[0] = (byte) 255; large[1] = (byte) 216;
        large[19998] = (byte) 255; large[19999] = (byte) 217;
        byte[] input = payload(0x82, large);
        frames.accept(Arrays.copyOfRange(input, 0, 16384), 16384);
        assertTrue(found.isEmpty());
        byte[] end = Arrays.copyOfRange(input, 16384, input.length);
        frames.accept(end, end.length);
        assertEquals(1, found.size()); assertArrayEquals(large, found.get(0));
    }

    @Test public void malformedPayloadFailsWithoutResynchronizing() {
        UvcFrames frames = new UvcFrames(1843200, ignored -> fail("No frame should be delivered"), NONE_INCOMPLETE);
        frames.accept(new byte[0], 0);
        assertThrows(IllegalStateException.class, () -> frames.accept(new byte[]{12, (byte) 128}, 2));
    }

    @Test public void incompleteJpegIsDroppedAndTheNextCompleteOneStillArrives() {
        List<byte[]> found = new ArrayList<>();
        int[] dropped = {0};
        UvcFrames frames = new UvcFrames(1843200, found::add, () -> dropped[0]++);
        frames.accept(new byte[0], 0);
        byte[] incomplete = payload(0x80, Arrays.copyOf(JPEG, JPEG.length - 2));
        frames.accept(incomplete, incomplete.length);
        byte[] next = payload(0x81, JPEG), after = payload(0x80, JPEG);
        frames.accept(next, next.length);
        // The cut frame is never published as a live picture; the stream goes on with the next one.
        assertEquals(1, dropped[0]);
        assertTrue(found.isEmpty());
        frames.accept(after, after.length);
        assertEquals(1, found.size()); assertArrayEquals(JPEG, found.get(0));
    }
}
