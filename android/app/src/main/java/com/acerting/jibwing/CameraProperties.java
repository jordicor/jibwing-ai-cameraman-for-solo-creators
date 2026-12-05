package com.acerting.jibwing;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/** Pocket 3 named status properties shared by zoom and recording settings. */
final class CameraProperties {
    static final List<String> TOPICS=List.of("cam_lens_state","cam_video_param_v2","cam_image_effect","cam_expo_param","cam_sensor_aspect_ratio");
    private static final int[] MIN_LENGTHS={16,2,6,22,1};
    static byte[] subscribe(String topic) {
        int index=TOPICS.indexOf(topic);
        if(index<0)throw new IllegalArgumentException("Unknown camera property");
        byte[] name=topic.getBytes(StandardCharsets.US_ASCII);
        return ByteBuffer.allocate(19+name.length).order(ByteOrder.LITTLE_ENDIAN)
            .put(new byte[]{2,2,0,0}).putInt(0x6a00+index).put(new byte[3])
            .putShort((short)(name.length+6)).putShort((short)name.length).put(name).putInt(0).array();
    }
    static final class Report {
        final String name;final byte[] data;final long at;
        Report(String name,byte[] data,long at){this.name=name;this.data=data;this.at=at;}
    }
    static Report topic(byte[] payload,long at) {
        if(payload.length<23||payload[0]!=2||payload[1]!=6||payload[2]!=0||payload[3]!=0)return null;
        int length=Protocol.u16(payload,13);
        if(15+length>payload.length)return null;
        String name=new String(payload,15,length,StandardCharsets.US_ASCII);
        int index=TOPICS.indexOf(name);if(index<0)return null;
        int start=23+length;
        if(start>payload.length||payload.length!=start+Protocol.u16(payload,start-2)||Protocol.u16(payload,11)!=payload.length-13)
            throw new IllegalStateException("Pocket returned an incomplete camera status property");
        byte[] data=Arrays.copyOfRange(payload,start,payload.length);
        if(data.length<MIN_LENGTHS[index])throw new IllegalStateException("Pocket returned an incomplete camera property value");
        return new Report(name,data,at);
    }
}
