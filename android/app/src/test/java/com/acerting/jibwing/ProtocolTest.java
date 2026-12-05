package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.List;

public class ProtocolTest {
    @Test public void lostCommandReusesWireBytesAndHasABoundedLifetime() {
        Protocol.CommandWindow window=new Protocol.CommandWindow();
        byte[] record=Protocol.packet(5,10,32,new Protocol.Message(2,1,123,0x40,2,2,new byte[]{1}).encode());
        window.remember(32,record,0);
        assertTrue(window.due(199).isEmpty());
        assertArrayEquals(record,window.due(200).get(0));
        assertArrayEquals(record,window.due(400).get(0));
        assertTrue(window.due(599).isEmpty());assertEquals(2,window.retransmissions);
        assertThrows(IllegalStateException.class,()->window.due(600));
    }
    @Test public void cumulativeAckHandlesWrapDuplicateAndUnrelatedCursors() {
        Protocol.CommandWindow window=new Protocol.CommandWindow();
        for(int sequence:new int[]{65528,0,8})window.remember(sequence,new byte[]{(byte)sequence},0);
        window.acknowledge(65528);window.acknowledge(65528);window.acknowledge(80);
        List<byte[]> due=window.due(200);assertEquals(2,due.size());
        assertArrayEquals(new byte[]{0},due.get(0));assertArrayEquals(new byte[]{8},due.get(1));
        window.acknowledge(8);assertTrue(window.due(2000).isEmpty());
    }
    @Test public void capturedWakeAndCorruptedNotification() {
        byte[] known=Protocol.hex("550f04a202f02b8040002b04002440");
        assertArrayEquals(known,new Protocol.Message(2,240,0x802b,0x40,0,0x2b,new byte[]{4,0}).encode());
        Protocol.Reader reader=new Protocol.Reader();
        byte[] corrupt=known.clone();corrupt[12]^=1;assertTrue(reader.feed(corrupt).isEmpty());
        assertTrue(reader.feed(Arrays.copyOfRange(known,0,6)).isEmpty());
        List<Protocol.Message> decoded=reader.feed(Arrays.copyOfRange(known,6,known.length));
        assertEquals(1,decoded.size());assertEquals(0x2b,decoded.get(0).id);
    }
    @Test public void capturedStickAxesAndBounds() {
        assertArrayEquals(Protocol.hex("00040000000400802200"),Protocol.stick(0,0));
        assertArrayEquals(Protocol.hex("da010000260600802200"),Protocol.stick(1,-1));
        assertThrows(IllegalArgumentException.class,()->Protocol.stick(Double.NaN,0));
    }
    @Test public void packetSizeAndChecksum() {
        byte[] packet=Protocol.packet(0,0x1234,0x5678,Protocol.handshake(0x1000));
        Protocol.validatePacket(packet);assertEquals(48,packet.length);
        assertThrows(IllegalArgumentException.class,()->Protocol.validatePacket(Arrays.copyOf(packet,packet.length-1)));
        packet[4]^=1;assertThrows(IllegalArgumentException.class,()->Protocol.validatePacket(packet));
    }
    @Test public void recordingTransitionsStayUncertain() {
        byte[] payload=new byte[58];payload[0]=(byte)0xc1;payload[57]=1;
        assertEquals(true,Protocol.state(payload).get("transitioning"));assertEquals(true,Protocol.state(payload).get("recording"));
        payload[0]=(byte)0x81;assertEquals(false,Protocol.state(payload).get("transitioning"));
    }
    @Test public void missingVideoFragmentNeverMergesDifferentPictures() {
        Protocol.VideoAssembler assembler=new Protocol.VideoAssembler();
        byte[] first=Protocol.buffer(30).put(new byte[12]).put(Protocol.hex("000001ff")).putInt(4)
            .put((byte)16).put(new byte[7]).put(new byte[]{1,2}).array();
        assertNull(assembler.feed(8,first));
        assertNull(assembler.feed(24,new byte[14]));
        assertEquals(1,assembler.dropped);
        byte[] next=Protocol.buffer(32).put(new byte[12]).put(Protocol.hex("000001ff")).putInt(4)
            .put((byte)16).put(new byte[7]).put(new byte[]{9,8,7,6}).array();
        assertArrayEquals(new byte[]{9,8,7,6},assembler.feed(32,next));
    }
    @Test public void annexBIncludesMixedPrefixesAndRejectsTruncatedSps() {
        List<byte[]> nals=H264.pictureNals(Protocol.hex("0000000167640000016801000000016555"));
        assertEquals(3,nals.size());assertArrayEquals(Protocol.hex("6764"),nals.get(0));
        assertThrows(IllegalArgumentException.class,()->H264.dimensions(nals.get(0)));
    }
}
