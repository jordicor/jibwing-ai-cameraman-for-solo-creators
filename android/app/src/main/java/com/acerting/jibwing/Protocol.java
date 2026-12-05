package com.acerting.jibwing;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pocket 3 wire framing. Derived from the MIT protocol references in THIRD_PARTY_NOTICES.md. */
final class Protocol {
    private static final class PendingPacket {
        final int sequence;final byte[] packet;final long firstSent;
        long lastSent;int attempts=1;
        PendingPacket(int sequence,byte[] packet,long now){this.sequence=sequence;this.packet=packet;firstSent=lastSent=now;}
    }
    /** Called under the link send lock; retransmission preserves both sequence numbers. */
    static final class CommandWindow {
        private final List<PendingPacket> pending=new ArrayList<>();
        int retransmissions;
        void remember(int sequence,byte[] packet,long now) {
            if(pending.size()>=64)throw new IllegalStateException("Pocket command acknowledgement window is full");
            pending.add(new PendingPacket(sequence,packet,now));
        }
        void acknowledge(int sequence) {
            for(int i=0;i<pending.size();i++)if(pending.get(i).sequence==sequence){pending.subList(0,i+1).clear();return;}
        }
        boolean contains(int sequence){for(PendingPacket item:pending)if(item.sequence==sequence)return true;return false;}
        List<byte[]> due(long now) {
            if(!pending.isEmpty()&&now-pending.get(0).firstSent>=600)
                throw new IllegalStateException("Pocket did not acknowledge its command packets within 600 ms");
            List<byte[]> packets=new ArrayList<>();
            for(PendingPacket item:pending)if(now-item.lastSent>=200&&item.attempts<3) {
                item.lastSent=now;item.attempts++;retransmissions++;packets.add(item.packet);
            }
            return packets;
        }
    }
    static final int MAX_VIDEO = 2 * 1024 * 1024;
    static final byte[] APP_INFO = new byte[62];
    static final byte[] PRESENCE = hex("170046237c415050000000000002");
    static final byte[] PAIR;
    static {
        APP_INFO[1] = 'A'; APP_INFO[2] = 'P'; APP_INFO[3] = 'P';
        APP_INFO[41] = 2; APP_INFO[50] = 2; APP_INFO[51] = 8;
        byte[] identity = "284ae5b8d76b3375a04a6417ad71bea3".getBytes(StandardCharsets.US_ASCII);
        ByteArrayOutputStream value = new ByteArrayOutputStream();
        value.write(identity.length); value.writeBytes(identity); value.writeBytes(new byte[]{4, 'o', 's', 'm', 'o'});
        PAIR = value.toByteArray();
    }
    static byte[] hex(String value) {
        byte[] result = new byte[value.length()/2];
        for (int i=0; i<result.length; i++) result[i]=(byte)Integer.parseInt(value.substring(i*2,i*2+2),16);
        return result;
    }
    static int u16(byte[] data, int offset) { return (data[offset]&255) | ((data[offset+1]&255)<<8); }
    static long u32(byte[] data, int offset) { return (u16(data,offset) | (long)u16(data,offset+2)<<16); }
    static ByteBuffer buffer(int size) { return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN); }
    static int crc(byte[] data, int length, int seed, int polynomial) {
        int value=seed;
        for (int i=0; i<length; i++) {
            value ^= data[i]&255;
            for (int bit=0; bit<8; bit++) value=(value>>>1)^((value&1)!=0?polynomial:0);
        }
        return value;
    }
    static final class Message {
        final int sender, receiver, sequence, flags, set, id;
        final byte[] payload;
        Message(int sender,int receiver,int sequence,int flags,int set,int id,byte[] payload) {
            this.sender=sender;this.receiver=receiver;this.sequence=sequence;this.flags=flags;this.set=set;this.id=id;this.payload=payload;
        }
        byte[] encode() {
            if(payload.length>1010) throw new IllegalArgumentException("DUML payload is too large");
            byte[] data=buffer(payload.length+13).put((byte)0x55).putShort((short)((payload.length+13)|0x400)).array();
            data[3]=(byte)crc(data,3,0x77,0x8c);
            ByteBuffer buffer=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);buffer.position(4);
            buffer.put((byte)sender).put((byte)receiver).putShort((short)sequence).put((byte)flags).put((byte)set).put((byte)id).put(payload)
                .putShort((short)crc(data,data.length-2,0x3692,0x8408));
            return data;
        }
        Message answer(byte[] body,int responseFlags) { return new Message(receiver,sender,sequence,responseFlags,set,id,body); }
    }
    static final class Reader {
        private byte[] pending=new byte[0];
        synchronized List<Message> feed(byte[] incoming) {
            byte[] data=Arrays.copyOf(pending,pending.length+incoming.length);
            System.arraycopy(incoming,0,data,pending.length,incoming.length);
            int pos=0; List<Message> result=new ArrayList<>();
            while(data.length-pos>=4) {
                if(data[pos]!=0x55 || crc(Arrays.copyOfRange(data,pos,pos+3),3,0x77,0x8c)!=(data[pos+3]&255)) {pos++;continue;}
                int size=u16(data,pos+1)&0x3ff;
                if(size<13) {pos++;continue;}
                if(data.length-pos<size) break;
                byte[] frame=Arrays.copyOfRange(data,pos,pos+size); pos+=size;
                if(crc(frame,size-2,0x3692,0x8408)!=u16(frame,size-2)) continue;
                result.add(new Message(frame[4]&255,frame[5]&255,u16(frame,6),frame[8]&255,frame[9]&255,frame[10]&255,Arrays.copyOfRange(frame,11,size-2)));
            }
            pending=Arrays.copyOfRange(data,pos,data.length);
            return result;
        }
    }
    static byte[] packet(int kind,int session,int sequence,byte[] payload) {
        if(payload.length+8>0x3fff) throw new IllegalArgumentException("Pocket packet is too large");
        byte[] result=buffer(payload.length+8).putShort((short)(0x8000|payload.length+8)).putShort((short)session)
            .putShort((short)sequence).put((byte)kind).put((byte)0).put(payload).array();
        for(int i=0;i<7;i++) result[7]^=result[i];
        return result;
    }
    static void validatePacket(byte[] data) {
        if(data.length<8 || (u16(data,0)&0x3fff)!=data.length) throw new IllegalArgumentException("Invalid Pocket packet size");
        byte checksum=0; for(int i=0;i<7;i++) checksum^=data[i];
        if(checksum!=data[7]) throw new IllegalArgumentException("Invalid Pocket packet checksum");
    }
    static byte[] handshake(int sequence) {
        ByteBuffer b=buffer(40).putShort((short)sequence);
        for(int[] pair:new int[][]{{100,100},{256,400},{20,100}})
            b.putShort((short)pair[0]).putShort((short)pair[1]).putShort((short)1472).putShort((short)20).put((byte)0).putShort((short)100);
        return b.put(new byte[]{1,1,4,1,2}).array();
    }
    static byte[] ack(int video,int received,int sent) {
        ByteBuffer b=buffer(26);
        for(int cursor:new int[]{video,received,sent}) b.putShort((short)cursor).putShort((short)cursor).putInt(0);
        return b.array();
    }
    static byte[] stick(double pan,double tilt) {
        if(!Double.isFinite(pan)||!Double.isFinite(tilt)||Math.abs(pan)>1||Math.abs(tilt)>1) throw new IllegalArgumentException("Invalid gimbal axes");
        return buffer(10).putShort((short)(1024+Math.round(550*tilt))).putShort((short)0)
            .putShort((short)(1024+Math.round(550*pan))).put(hex("00802200")).array();
    }
    /** The gimbal's 04/05 report, about ten a second: {pan, tilt} degrees, 0, 0 the Pocket's front and level, right
     *  and up positive. Pan comes wrapped to -180..180; the stick only reaches -48..225 (measured 2026-11-28), so a
     *  report below -90 is past 180 to the right. */
    static double[] attitude(byte[] data) {
        if(data.length<22) throw new IllegalArgumentException("Incomplete gimbal attitude");
        double pan=(short)u16(data,4)/10.0,tilt=-(short)u16(data,20)/10.0;
        return new double[]{pan<-90?pan+360:pan,tilt};
    }
    static Map<String,Object> state(byte[] data) {
        if(data.length<58) throw new IllegalArgumentException("Incomplete camera state");
        Map<String,Object> state=new LinkedHashMap<>();
        state.put("recording",(data[0]&0x80)!=0);state.put("transitioning",(data[0]&0x40)!=0);state.put("storing",(data[2]&8)!=0);
        state.put("capture_mode",data[57]&255);state.put("total_mb",u32(data,5));state.put("free_mb",u32(data,9));
        state.put("remaining_seconds",u32(data,17));state.put("elapsed_seconds",u16(data,29));
        return state;
    }
    static final class VideoAssembler {
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        private int remaining=0,next=-1;
        long dropped=0;
        byte[] feed(int sequence,byte[] payload) {
            if(payload.length<12) throw new IllegalArgumentException("Incomplete video routing header");
            boolean contiguous=next<0||sequence==next; next=(sequence+8)&0xffff;
            int start=12;
            if(payload.length>=16&&payload[12]==0&&payload[13]==0&&payload[14]==1&&(payload[15]&255)==255) {
                if(remaining>0) dropped++;
                bytes.reset();
                if(payload.length<24) throw new IllegalArgumentException("Incomplete video header");
                long size=u32(payload,16); int header=payload[20]&0x3f;
                if(size<=0||size>MAX_VIDEO||header<12||12+header>payload.length) throw new IllegalArgumentException("Invalid video frame size");
                remaining=(int)size;start+=header;
            } else if(!contiguous) {dropped++;remaining=0;bytes.reset();return null;}
            else if(remaining==0) return null;
            int count=Math.min(remaining,payload.length-start);bytes.write(payload,start,count);remaining-=count;
            if(remaining>0) return null;
            byte[] result=bytes.toByteArray();bytes.reset();return result;
        }
    }
}
