package com.acerting.jibwing;

import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Hardware decoding stays on the phone; only requested JPEGs cross the cellular link. */
final class PreviewDecoder implements AutoCloseable {
    private final ArrayBlockingQueue<Input> queue=new ArrayBlockingQueue<>(24);
    private final Object frameLock=new Object();
    private final Thread worker=new Thread(this::run,"Pocket-preview");
    private volatile boolean closed;
    private volatile Exception failure;
    private volatile Frame frame;
    private MediaCodec codec;
    private byte[] sps,pps;
    private long decoded;
    private static final class Input {
        final byte[] bytes;final long at;
        Input(byte[] bytes,long startedAt){this.bytes=bytes;at=startedAt*1000;}
    }
    private static final class Frame {
        final byte[] pixels;final int width,height;final long at;
        Frame(byte[] pixels,int width,int height,long at){this.pixels=pixels;this.width=width;this.height=height;this.at=at;}
    }
    PreviewDecoder(){worker.start();}
    void feed(byte[] accessUnit,long startedAt) {
        check();
        if(!queue.offer(new Input(accessUnit,startedAt))) throw new IllegalStateException("Phone video decoder cannot keep up");
    }
    void check(){if(failure!=null)throw new IllegalStateException("Pocket decoder failed: "+failure.getMessage(),failure);if(closed)throw new IllegalStateException("Pocket decoder is closed");}
    double ageSeconds(){Frame current=frame;return current==null?Double.POSITIVE_INFINITY:(SystemClock.elapsedRealtime()-current.at)/1000.0;}
    byte[] preview() {
        check();Frame current=frame;
        if(current==null||SystemClock.elapsedRealtime()-current.at>1500)return null;
        return encode(current);
    }
    java.util.Map<String,Object> picture() throws InterruptedException {
        long requested=SystemClock.elapsedRealtime(),deadline=requested+2500;Frame current;
        synchronized(frameLock) {
            while(true) {
                check();current=frame;
                if(current!=null&&current.at>requested)break;
                if(SystemClock.elapsedRealtime()>=deadline)throw new IllegalStateException("Pocket did not deliver a new picture");
                frameLock.wait(100);
            }
        }
        byte[] jpeg=encode(current);
        if(jpeg.length>1024*1024)throw new IllegalStateException("Pocket picture is too large");
        return java.util.Map.of("jpeg",android.util.Base64.encodeToString(jpeg,android.util.Base64.NO_WRAP),
            "age_ms",SystemClock.elapsedRealtime()-current.at,"captured_at_ms",current.at,"service_ms",SystemClock.elapsedRealtime()-requested);
    }
    private byte[] encode(Frame current) {
        ByteArrayOutputStream result=new ByteArrayOutputStream();
        if(!new YuvImage(current.pixels,ImageFormat.NV21,current.width,current.height,null)
            .compressToJpeg(new Rect(0,0,current.width,current.height),80,result))throw new IllegalStateException("Could not encode Pocket picture");
        return result.toByteArray();
    }
    private void configure() throws Exception {
        int[] size=H264.dimensions(sps);
        codec=MediaCodec.createDecoderByType("video/avc");
        MediaFormat format=MediaFormat.createVideoFormat("video/avc",size[0],size[1]);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,Protocol.MAX_VIDEO);
        format.setByteBuffer("csd-0",ByteBuffer.wrap(H264.annex(sps)));
        format.setByteBuffer("csd-1",ByteBuffer.wrap(H264.annex(pps)));
        codec.configure(format,null,null,0);codec.start();
    }
    private void run() {
        try {
            while(!closed) {
                Input input=queue.poll(20,TimeUnit.MILLISECONDS);
                if(input!=null) {
                    java.util.List<byte[]> nals=H264.pictureNals(input.bytes);
                    boolean vcl=false;
                    for(byte[] nal:nals) {
                        int type=nal[0]&31;
                        if(type==7) {
                            if(codec!=null&&!Arrays.equals(sps,nal))throw new IllegalStateException("Preview format changed; reconnect the camera");
                            sps=nal;
                        } else if(type==8) pps=nal;
                        else if(type>=1&&type<=5)vcl=true;
                    }
                    if(codec==null&&sps!=null&&pps!=null) configure();
                    if(codec!=null&&vcl) {
                        int bytes=0;for(byte[] nal:nals)bytes+=4+nal.length;
                        drain();
                        int index=codec.dequeueInputBuffer(20000);
                        if(index<0)throw new IllegalStateException("Phone decoder input stalled");
                        ByteBuffer buffer=codec.getInputBuffer(index);
                        if(buffer==null||buffer.capacity()<bytes)throw new IllegalStateException("AVC input is too large");
                        buffer.clear();
                        for(byte[] nal:nals)buffer.put((byte)0).put((byte)0).put((byte)0).put((byte)1).put(nal);
                        codec.queueInputBuffer(index,0,bytes,input.at,0);
                    }
                }
                if(codec!=null)drain();
            }
        } catch(InterruptedException error) {if(!closed)failure=error;Thread.currentThread().interrupt();}
        catch(Exception error){failure=error;}
        finally {if(codec!=null){try{codec.stop();}finally{codec.release();}}}
    }
    private void drain() {
        MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
        while(true) {
            int index=codec.dequeueOutputBuffer(info,0);
            if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED)continue;
            if(index<0)return;
            try {
                long now=info.presentationTimeUs/1000;
                // Retain at most two fresh stills per second; JPEG encoding happens only on demand.
                if(frame==null||now-frame.at>=450)try(Image image=codec.getOutputImage(index)) {
                    if(image==null)throw new IllegalStateException("Decoder did not supply a YUV picture");
                    Rect crop=image.getCropRect();int width=crop.width(),height=crop.height();
                    ByteBuffer[] planes=new ByteBuffer[3];int[] rowStrides=new int[3],pixelStrides=new int[3];
                    for(int plane=0;plane<3;plane++) {
                        Image.Plane p=image.getPlanes()[plane];planes[plane]=p.getBuffer();
                        rowStrides[plane]=p.getRowStride();pixelStrides[plane]=p.getPixelStride();
                    }
                    byte[] pixels=Yuv.nv21(planes,rowStrides,pixelStrides,crop.left,crop.top,width,height);
                    synchronized(frameLock){frame=new Frame(pixels,width,height,now);frameLock.notifyAll();}
                }
                decoded++;
            } finally {codec.releaseOutputBuffer(index,false);}
        }
    }
    long frames(){return decoded;}
    @Override public void close() throws InterruptedException {closed=true;queue.clear();worker.interrupt();worker.join(2000);if(worker.isAlive())throw new IllegalStateException("Video decoder did not stop");}
}
