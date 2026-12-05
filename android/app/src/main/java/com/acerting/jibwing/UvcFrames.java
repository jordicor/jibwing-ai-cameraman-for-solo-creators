package com.acerting.jibwing;

import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/**
 * Reassembles bulk UVC payloads; both FID transitions and EOF finish a frame. A frame missing part of its JPEG
 * (a USB transfer lost while the phone is busy) is never published: it is dropped and reported to
 * {@code incomplete}. The reader ends the link when no complete frame arrives for a while.
 */
final class UvcFrames {
    private final int payloadLimit;
    private final Consumer<byte[]> receiver;
    private final Runnable incomplete;
    private final ByteArrayOutputStream frame = new ByteArrayOutputStream();
    private boolean synchronizedPayload;
    private int payloadRead, flags, previousId = -1;

    UvcFrames(int payloadLimit, Consumer<byte[]> receiver, Runnable incomplete) {
        if (payloadLimit < 512 || payloadLimit > 8 * 1024 * 1024)
            throw new IllegalArgumentException("Invalid UVC payload size");
        this.payloadLimit = payloadLimit;
        this.receiver = receiver;
        this.incomplete = incomplete;
    }

    int readLength() { return Math.min(16384, payloadLimit - payloadRead); }

    void accept(byte[] chunk, int count) {
        int requested = readLength();
        if (count < 0 || count > requested || count > chunk.length)
            throw new IllegalStateException("USB video transfer failed");
        // A new reader can join a still-active device in the middle of a payload.
        // Align once at a short transfer, never resynchronize after malformed data.
        if (!synchronizedPayload) {
            if (count < requested) synchronizedPayload = true;
            return;
        }
        int header = 0;
        if (payloadRead == 0) {
            if (count < 2) throw new IllegalStateException("Missing UVC video header");
            header = chunk[0] & 255;
            flags = chunk[1] & 255;
            if (header < 2 || header > count || (flags & 64) != 0)
                throw new IllegalStateException("Malformed UVC video payload");
            int id = flags & 1;
            if (id != previousId) {
                deliver();
                previousId = id;
            }
        }
        if (frame.size() + count - header > 1024 * 1024)
            throw new IllegalStateException("Pocket MJPEG frame exceeds 1 MiB");
        frame.write(chunk, header, count - header);
        payloadRead += count;
        if (count < requested || payloadRead == payloadLimit) {
            payloadRead = 0;
            if ((flags & 2) != 0) deliver();
        }
    }

    private void deliver() {
        if (frame.size() == 0) return;
        byte[] jpeg = frame.toByteArray();
        frame.reset();
        if (jpeg.length < 4 || jpeg[0] != (byte) 255 || jpeg[1] != (byte) 216
                || jpeg[jpeg.length - 2] != (byte) 255 || jpeg[jpeg.length - 1] != (byte) 217) {
            incomplete.run();
            return;
        }
        receiver.accept(jpeg);
    }
}
