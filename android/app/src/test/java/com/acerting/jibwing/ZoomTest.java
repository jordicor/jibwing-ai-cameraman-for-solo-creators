package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

public class ZoomTest {
    @Test public void nativePayloadAndLimitsMatchThePocketProtocol() {
        assertArrayEquals(Protocol.hex("0a4eb201"),Zoom.command(434));
        assertEquals(2,Zoom.limit(1,0x10),0);
        assertEquals(3,Zoom.limit(1,0x2d),0);
        assertEquals(4,Zoom.limit(1,0x0a),0);
        assertThrows(IllegalArgumentException.class,()->Zoom.limit(0,0x0a));
        assertThrows(IllegalArgumentException.class,()->Zoom.limit(1,255));
        assertThrows(IllegalArgumentException.class,()->Zoom.factor(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->Zoom.factor(4.1));
    }
    @Test public void topicSubscriptionAndReadbackRejectIncompletePayloads() {
        byte[] name=Zoom.TOPICS[0].getBytes(StandardCharsets.US_ASCII);
        byte[] subscription=CameraProperties.subscribe(Zoom.TOPICS[0]);
        assertEquals(0x6a00,ByteBuffer.wrap(subscription).order(ByteOrder.LITTLE_ENDIAN).getInt(4));
        assertEquals(name.length+6,Protocol.u16(subscription,11));
        int rest=2+name.length+8+16;
        byte[] payload=ByteBuffer.allocate(13+rest).order(ByteOrder.LITTLE_ENDIAN)
            .put(new byte[]{2,6,0,0}).put(new byte[7]).putShort((short)rest).putShort((short)name.length)
            .put(name).put(new byte[6]).putShort((short)16).put(new byte[14]).putShort((short)434).array();
        assertEquals(434,Zoom.position(CameraProperties.topic(payload,100).data));
        assertNull(CameraProperties.topic(new byte[]{0},100));
        assertThrows(IllegalStateException.class,()->CameraProperties.topic(java.util.Arrays.copyOf(payload,payload.length-1),100));
    }
}
