package com.acerting.jibwing;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Wire format and one short-lived view, with no person recognition or saved appearance. */
final class Tracking {
    static long observationSkew(long pictured,long subjectAt) {
        long skew=Math.abs(pictured-subjectAt);
        if(skew>250)throw new IllegalStateException("The tracking picture and subject report are too far apart; request a new selection");
        return skew;
    }
    static byte[] selfieParameter(Boolean enabled) {
        return enabled==null?Protocol.hex("00012400"):Protocol.hex(enabled?"010124000101":"010124000100");
    }
    static boolean selfieState(byte[] reply) {
        if(reply.length!=7||reply[0]!=0||reply[1]!=0||reply[2]!=1||reply[3]!=0x24||reply[4]!=0||reply[5]!=1||(reply[6]!=0&&reply[6]!=1))
            throw new IllegalStateException("Pocket returned an unknown FT (Selfie) setting");
        return reply[6]==1;
    }
    private String viewId="";
    private long viewAt;
    String issue(long now){viewId=UUID.randomUUID().toString().replace("-","");viewAt=now;return viewId;}
    void invalidate(){viewId="";}
    void require(String id,long now) {
        if(viewId.isEmpty()||!viewId.equals(id)||now-viewAt>10000)
            throw new IllegalArgumentException("The tracking view expired or the camera moved; request a new tracking view");
    }
    void consume(String id,long now) {
        require(id,now);
        invalidate();
    }
    static double[] box(List<?> values) {
        if(values==null||values.size()!=4)throw new IllegalArgumentException("Tracking box needs center_x, center_y, width, height");
        double[] box=new double[4];
        for(int i=0;i<4;i++) {
            if(!(values.get(i) instanceof Number))throw new IllegalArgumentException("Tracking box coordinates must be numbers");
            box[i]=((Number)values.get(i)).doubleValue();
            if(!Double.isFinite(box[i]))throw new IllegalArgumentException("Tracking box coordinates must be finite");
        }
        double x=box[0],y=box[1],w=box[2],h=box[3];
        if(w<.01||w>1||h<.01||h>1||x<w/2||x>1-w/2||y<h/2||y>1-h/2)
            throw new IllegalArgumentException("Tracking box must fit inside the image and span at least one percent per side");
        return box;
    }
    static byte[] selection(int target,List<?> values) {
        if(target<1||target>65535)throw new IllegalArgumentException("Invalid tracking target identifier");
        double[] box=box(values);ByteBuffer data=ByteBuffer.allocate(21).order(ByteOrder.LITTLE_ENDIAN);
        data.put(new byte[]{1,0,0}).putShort((short)target);
        for(double value:box)data.putFloat((float)value);
        return data.array();
    }
    static final class Subject {
        final byte[] payload;final long at;
        Subject(byte[] payload,long at){this.payload=payload.clone();this.at=at;}
    }
    static Map<String,Object> state(byte[] reply,Subject subject,long now) {
        if(reply.length!=4||reply[0]!=0||(reply[1]!=0&&reply[1]!=1))throw new IllegalStateException("Pocket returned an unknown native tracking state");
        boolean active=reply[1]==1;Map<String,Object> result=new HashMap<>();
        result.put("active",active);result.put("target_id",Protocol.u16(reply,2));result.put("subject_visible",false);
        if(subject!=null) {
            if(subject.payload.length!=23)throw new IllegalStateException("Pocket returned an incomplete subject report");
            ByteBuffer data=ByteBuffer.wrap(subject.payload).order(ByteOrder.LITTLE_ENDIAN);
            float x=data.getFloat(7),y=data.getFloat(11),w=data.getFloat(15),h=data.getFloat(19);
            long age=Math.max(0,now-subject.at);
            // Captured on Pocket 3: 20 while holding, 1 during loss, sometimes with the previous nonzero box.
            boolean visible=active&&age<=750&&data.getFloat(3)==20&&Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(w)&&Float.isFinite(h)&&w>0&&h>0;
            result.put("subject_age_seconds",age/1000.0);result.put("subject_visible",visible);
            if(visible)result.put("box",List.of(x,y,w,h));
        }
        return result;
    }
}
