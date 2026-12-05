package com.acerting.jibwing;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Annex B and SPS dimensions, based on Kaze's MIT-licensed Pocket3H264Sps. */
final class H264 {
    /** Preview pixels need picture/parameter NALs, not camera timing SEI or access-unit delimiters.
     *  Passing those auxiliary NALs to the S22 Exynos decoder drops nearly every inter frame. */
    static List<byte[]> pictureNals(byte[] data) {
        List<byte[]> result=new ArrayList<>();int start=-1;
        for(int i=0;i+3<data.length;) {
            int prefix=data[i]==0&&data[i+1]==0?(data[i+2]==1?3:data[i+2]==0&&data[i+3]==1?4:0):0;
            if(prefix>0) {
                if(start>=0&&i>start) addPictureNal(result,data,start,i);
                start=i+prefix;i=start;
                // DJI's 25-byte private SEI is not escaped and can contain false Annex B prefixes.
                if(start+3<=data.length&&data[start]==6&&(data[start+1]&255)==240&&data[start+2]==25) {
                    int end=start+29;
                    if(end>data.length||(data[end-1]&255)!=128)throw new IllegalArgumentException("Invalid DJI video metadata");
                    i=end;
                }
            } else i++;
        }
        if(start>=0&&start<data.length) addPictureNal(result,data,start,data.length);
        return result;
    }
    private static void addPictureNal(List<byte[]> result,byte[] data,int start,int end) {
        int type=data[start]&31;
        if(type!=6&&type!=9)result.add(Arrays.copyOfRange(data,start,end));
    }
    static byte[] annex(byte[] nal) {
        byte[] result=new byte[nal.length+4];result[3]=1;System.arraycopy(nal,0,result,4,nal.length);return result;
    }
    static int[] dimensions(byte[] sps) {
        if(sps.length<5||(sps[0]&31)!=7) throw new IllegalArgumentException("Invalid AVC parameter set");
        ByteArrayOutputStream rbsp=new ByteArrayOutputStream();int zeros=0;
        for(int i=1;i<sps.length;i++) {
            int value=sps[i]&255;
            if(zeros>=2&&value==3) {zeros=0;continue;}
            rbsp.write(value);zeros=value==0?zeros+1:0;
        }
        Bits bits=new Bits(rbsp.toByteArray());int profile=bits.read(8);bits.read(16);bits.ue();
        int chroma=1;boolean separate=false;
        if(Set.of(100,110,122,244,44,83,86,118,128,138,139,134,135).contains(profile)) {
            chroma=bits.ue();if(chroma>3) throw new IllegalArgumentException("Invalid AVC chroma format");
            if(chroma==3) separate=bits.read(1)==1;
            bits.ue();bits.ue();bits.read(1);
            if(bits.read(1)==1) for(int i=0;i<(chroma==3?12:8);i++) if(bits.read(1)==1) {
                int last=8,next=8;
                for(int j=0;j<(i<6?16:64);j++) {if(next!=0) next=(last+bits.se()+256)%256;if(next!=0) last=next;}
            }
        }
        bits.ue();int order=bits.ue();
        if(order==0) bits.ue();
        else if(order==1) {bits.read(1);bits.se();bits.se();int count=bits.ue();if(count>256) throw new IllegalArgumentException("Invalid AVC cycle");for(int i=0;i<count;i++)bits.se();}
        bits.ue();bits.read(1);int width=(bits.ue()+1)*16,height=bits.ue()+1,frame=bits.read(1);
        if(frame==0) bits.read(1);bits.read(1);height*=16*(2-frame);
        if(bits.read(1)==1) {
            int left=bits.ue(),right=bits.ue(),top=bits.ue(),bottom=bits.ue();
            int type=separate?0:chroma,unitX=(type==1||type==2)?2:1,unitY=(type==1?2:1)*(2-frame);
            width-=(left+right)*unitX;height-=(top+bottom)*unitY;
        }
        if(width<=0||height<=0||width>4096||height>4096||(long)width*height>3840L*2160)
            throw new IllegalArgumentException("Unsupported Pocket preview dimensions");
        return new int[]{width,height};
    }
    private static final class Bits {
        private final byte[] data;private int offset;
        Bits(byte[] data){this.data=data;}
        int read(int count) {
            if(count<0||count>31||offset+count>data.length*8) throw new IllegalArgumentException("Truncated AVC parameter set");
            int result=0;for(int i=0;i<count;i++,offset++)result=(result<<1)|((data[offset/8]>>>(7-offset%8))&1);return result;
        }
        int ue() {int zeros=0;while(read(1)==0)if(++zeros>24)throw new IllegalArgumentException("Invalid AVC code");return (1<<zeros)-1+read(zeros);}
        int se(){int value=ue();return (value&1)==0?-value/2:(value+1)/2;}
    }
}
