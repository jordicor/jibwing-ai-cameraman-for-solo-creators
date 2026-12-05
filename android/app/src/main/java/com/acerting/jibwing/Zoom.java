package com.acerting.jibwing;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Pocket 3 native digital zoom; never changes capture mode or resolution. */
final class Zoom {
    static final String[] TOPICS={"cam_lens_state","cam_video_param_v2"};
    static final int UNITS=217;
    static double factor(double value) {
        if(!Double.isFinite(value)||value<1||value>4)throw new IllegalArgumentException("Zoom factor must be a finite number within 1..4");
        return value;
    }
    static double limit(int mode,int resolution) {
        if(mode!=1)throw new IllegalArgumentException("Native Wi-Fi zoom currently requires normal Video mode; select it on the Pocket");
        switch(resolution) {
            case 0x0a:case 0x0c:case 0x42:case 0x69:return 4;
            case 0x2d:case 0x43:case 0x5f:case 0x6a:return 3;
            case 0x10:case 0x67:case 0x7d:case 0x6b:case 0x6c:return 2;
            default:throw new IllegalArgumentException("The Pocket's current resolution has no qualified zoom limit");
        }
    }
    static int position(byte[] data) {
        int value=Protocol.u16(data,14);
        if(value<UNITS||value>4*UNITS)throw new IllegalStateException("Pocket returned an unknown digital zoom position");
        return value;
    }
    static byte[] command(int target) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).put((byte)0x0a).put((byte)0x4e).putShort((short)target).array();
    }
}
