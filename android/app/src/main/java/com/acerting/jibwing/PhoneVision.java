package com.acerting.jibwing;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.hardware.camera2.*;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Range;
import android.util.Size;
import android.view.OrientationEventListener;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Phone stills are independent of the Pocket connection. No images are saved to disk. */
final class PhoneVision implements AutoCloseable {
    private final Context context;
    private final boolean enabled;
    private final CameraManager manager;
    private final HandlerThread thread=new HandlerThread("Jibwing-phone-camera");
    private final Handler handler;
    private final OrientationEventListener orientation;
    private final AtomicReference<Capture> active=new AtomicReference<>();
    private final Set<Capture> captures=ConcurrentHashMap.newKeySet();
    private volatile boolean closed;
    private long generation;
    private volatile int deviceDegrees;

    PhoneVision(Context context,boolean enabled) {
        this.context=context;this.enabled=enabled;manager=context.getSystemService(CameraManager.class);
        thread.start();handler=new Handler(thread.getLooper());
        orientation=new OrientationEventListener(context){
            @Override public void onOrientationChanged(int degrees){if(degrees!=ORIENTATION_UNKNOWN)deviceDegrees=((degrees+45)/90*90)%360;}
        };
        if(enabled)orientation.enable();
    }
    static void source(String source) {
        if(source==null||!source.matches("phone:[A-Za-z0-9_.-]{1,64}"))
            throw new IllegalArgumentException("Choose a phone camera ID from vision_sources");
    }
    static float zoom(double value,float minimum,float maximum) {
        float ratio=(float)value;
        if(!Double.isFinite(value)||!Float.isFinite(ratio)||ratio<minimum||ratio>maximum)
            throw new IllegalArgumentException("Phone camera zoom must be within "+minimum+".."+maximum);
        return ratio;
    }
    // OrientationEventListener angles have the opposite sign to Display rotation.
    static int rotation(int sensor,int device,boolean front) {return (sensor+(front?-device:device)+360)%360;}

    private CameraCharacteristics characteristics(String source) throws Exception {
        source(source);
        if(!Arrays.asList(manager.getCameraIdList()).contains(source.substring(6)))
            throw new IllegalArgumentException("That phone camera is unavailable; refresh vision_sources");
        CameraCharacteristics info=manager.getCameraCharacteristics(source.substring(6));
        Integer facing=info.get(CameraCharacteristics.LENS_FACING);
        if(facing==null||(facing!=CameraCharacteristics.LENS_FACING_FRONT&&facing!=CameraCharacteristics.LENS_FACING_BACK))
            throw new IllegalArgumentException("Choose a front or rear phone camera");
        return info;
    }
    private static Map<String,Object> description(String id,CameraCharacteristics info) {
        boolean front=Objects.equals(info.get(CameraCharacteristics.LENS_FACING),CameraCharacteristics.LENS_FACING_FRONT);
        Range<Float> range=info.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
        // A camera without ratio control is offered at its native view only.
        return Map.of("id","phone:"+id,"label",(front?"Phone front":"Phone rear")+" ("+id+")",
            "facing",front?"front":"back","min_zoom",range==null?1f:range.getLower(),
            "max_zoom",range==null?1f:range.getUpper());
    }
    Map<String,Object> sources() throws Exception {
        List<Map<String,Object>> sources=new ArrayList<>();
        sources.add(Map.of("id","pocket","label","Pocket","facing","external","zoom_control","camera_zoom"));
        if(enabled)for(String id:manager.getCameraIdList()) {
            CameraCharacteristics info=manager.getCameraCharacteristics(id);
            Integer facing=info.get(CameraCharacteristics.LENS_FACING);
            if(facing!=null&&(facing==CameraCharacteristics.LENS_FACING_FRONT||facing==CameraCharacteristics.LENS_FACING_BACK))
                sources.add(description(id,info));
        }
        return Map.of("phone_cameras_enabled",enabled,"sources",sources);
    }
    @SuppressLint("MissingPermission")
    Map<String,Object> picture(String source,double requestedZoom,long admittedGeneration) throws Exception {
        requireGeneration(admittedGeneration);
        if(!enabled)throw new IllegalStateException("Enable phone cameras before connecting Jibwing");
        if(context.checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
            throw new IllegalStateException("Grant Jibwing camera permission, then reconnect");
        CameraCharacteristics info=characteristics(source);
        Map<String,Object> description=description(source.substring(6),info);
        float ratio=zoom(requestedZoom,((Number)description.get("min_zoom")).floatValue(),((Number)description.get("max_zoom")).floatValue());
        android.hardware.camera2.params.StreamConfigurationMap formats=info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        Size[] sizes=formats==null?null:formats.getOutputSizes(ImageFormat.YUV_420_888);
        if(sizes==null)throw new IllegalStateException("This phone camera does not expose preview frames");
        Size size=Arrays.stream(sizes).filter(s->s.getWidth()<=1280&&s.getHeight()<=960&&s.getWidth()>=320&&s.getHeight()>=240)
            .max(Comparator.comparingLong(s->(long)s.getWidth()*s.getHeight()))
            .orElseThrow(()->new IllegalStateException("This camera has no supported preview size"));
        Integer sensor=info.get(CameraCharacteristics.SENSOR_ORIENTATION);
        if(sensor==null)throw new IllegalStateException("The camera did not report its sensor orientation");
        int degrees=rotation(sensor,deviceDegrees,description.get("facing").equals("front"));
        Capture capture;
        synchronized(this) {
            requireGeneration(admittedGeneration);
            if(active.get()!=null)throw new IllegalStateException("Another phone picture is still being captured");
            capture=new Capture(size,degrees,ratio,info.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)!=null);
            captures.add(capture);active.set(capture);
        }
        long started=SystemClock.elapsedRealtime();
        try {
            synchronized(this) {
                requireGeneration(admittedGeneration);
                capture.opening=true;
                try{manager.openCamera(source.substring(6),capture.callback,handler);}
                catch(Exception error){capture.opening=false;throw error;}
            }
            Map<String,Object> result=new HashMap<>(capture.frame.get(6,TimeUnit.SECONDS));
            long captured=((Number)result.remove("received_at_ms")).longValue();
            result.put("age_ms",SystemClock.elapsedRealtime()-captured);result.put("service_ms",SystemClock.elapsedRealtime()-started);
            result.put("source",description);result.put("zoom",ratio);result.put("mirrored",false);
            requireGeneration(admittedGeneration);
            return result;
        }catch(TimeoutException error){throw new IllegalStateException("The phone camera did not deliver a confirmed fresh picture within six seconds",error);}
        catch(ExecutionException error){throw new IllegalStateException("Phone camera capture failed: "+error.getCause().getMessage(),error.getCause());}
        finally {capture.close();active.compareAndSet(capture,null);}
    }
    synchronized long generation(){return generation;}
    synchronized void requireGeneration(long expected) {
        if(closed||generation!=expected)throw new IllegalStateException("Phone picture canceled because image sharing or the conversation changed");
    }
    synchronized void deliver(long expected,Runnable send) {requireGeneration(expected);send.run();}
    synchronized void cancel(){generation++;Capture capture=active.get();if(capture!=null)capture.close();}
    @Override public synchronized void close(){
        closed=true;cancel();orientation.disable();
        for(Capture capture:captures)capture.close();
        if(captures.isEmpty())thread.quitSafely();
    }
    private synchronized void released(Capture capture) {
        captures.remove(capture);
        if(closed&&captures.isEmpty())thread.quitSafely();
    }

    private final class Capture implements AutoCloseable {
        final CompletableFuture<Map<String,Object>> frame=new CompletableFuture<>();
        final ImageReader reader;
        final int degrees;
        final float ratio;
        final boolean ratioControl;
        private CameraDevice device;
        private CameraCaptureSession session;
        private boolean ended;
        private volatile boolean opening;
        private boolean readerClosed;
        private long firstFrame;
        private int frames;
        private Float confirmedZoom;

        Capture(Size size,int degrees,float ratio,boolean ratioControl) {
            this.degrees=degrees;this.ratio=ratio;this.ratioControl=ratioControl;
            reader=ImageReader.newInstance(size.getWidth(),size.getHeight(),ImageFormat.YUV_420_888,2);
            reader.setOnImageAvailableListener(r->{
                try(Image image=r.acquireLatestImage()) {
                    if(image==null||frame.isDone())return;
                    long now=SystemClock.elapsedRealtime();if(firstFrame==0)firstFrame=now;
                    if(++frames<4||now-firstFrame<250||confirmedZoom==null)return;
                    if(Math.abs(confirmedZoom-ratio)>.02f)throw new IllegalStateException("Android did not confirm the requested phone zoom");
                    Rect crop=image.getCropRect();Image.Plane[] planes=image.getPlanes();
                    ByteBuffer[] buffers=new ByteBuffer[3];int[] rows=new int[3],pixels=new int[3];
                    for(int i=0;i<3;i++){buffers[i]=planes[i].getBuffer();rows[i]=planes[i].getRowStride();pixels[i]=planes[i].getPixelStride();}
                    byte[] nv21=Yuv.nv21(buffers,rows,pixels,crop.left,crop.top,crop.width(),crop.height());
                    ByteArrayOutputStream jpeg=new ByteArrayOutputStream();
                    if(!new YuvImage(nv21,ImageFormat.NV21,crop.width(),crop.height(),null).compressToJpeg(new Rect(0,0,crop.width(),crop.height()),85,jpeg))
                        throw new IllegalStateException("Could not encode phone picture");
                    byte[] bytes=jpeg.toByteArray();int width=crop.width(),height=crop.height();
                    if(degrees!=0) {
                        Bitmap original=BitmapFactory.decodeByteArray(bytes,0,bytes.length);Matrix matrix=new Matrix();matrix.postRotate(degrees);
                        Bitmap rotated=Bitmap.createBitmap(original,0,0,original.getWidth(),original.getHeight(),matrix,true);
                        try {jpeg.reset();if(!rotated.compress(Bitmap.CompressFormat.JPEG,85,jpeg))throw new IllegalStateException("Could not orient phone picture");
                            bytes=jpeg.toByteArray();width=rotated.getWidth();height=rotated.getHeight();}
                        finally {rotated.recycle();if(original!=rotated)original.recycle();}
                    }
                    if(bytes.length>1024*1024)throw new IllegalStateException("Phone picture exceeds the image limit");
                    frame.complete(Map.of("jpeg",android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP),
                        "received_at_ms",now,"width",width,"height",height,"rotation_degrees",degrees));
                }catch(Exception error){frame.completeExceptionally(error);}
            },handler);
        }
        final CameraDevice.StateCallback callback=new CameraDevice.StateCallback(){
            @Override public void onOpened(CameraDevice camera) {
                boolean canceled;
                synchronized(Capture.this){device=camera;opening=false;canceled=ended;}
                if(canceled){cleanup();return;}
                try {camera.createCaptureSession(List.of(reader.getSurface()),new CameraCaptureSession.StateCallback(){
                    @Override public void onConfigured(CameraCaptureSession configured) {
                        synchronized(Capture.this){if(ended){configured.close();return;}session=configured;}
                        try {
                            CaptureRequest.Builder request=camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                            request.addTarget(reader.getSurface());if(ratioControl)request.set(CaptureRequest.CONTROL_ZOOM_RATIO,ratio);
                            configured.setRepeatingRequest(request.build(),new CameraCaptureSession.CaptureCallback(){
                                @Override public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest r,TotalCaptureResult result) {
                                    confirmedZoom=ratioControl?result.get(CaptureResult.CONTROL_ZOOM_RATIO):1f;
                                }
                                @Override public void onCaptureFailed(CameraCaptureSession s,CaptureRequest r,CaptureFailure failure) {
                                    frame.completeExceptionally(new IllegalStateException("Android refused the phone capture"));
                                }
                            },handler);
                        }catch(Exception error){frame.completeExceptionally(error);}
                    }
                    @Override public void onConfigureFailed(CameraCaptureSession session){frame.completeExceptionally(new IllegalStateException("Android refused the phone camera session"));}
                },handler);}catch(Exception error){frame.completeExceptionally(error);}
            }
            @Override public void onDisconnected(CameraDevice camera){device=camera;opening=false;frame.completeExceptionally(new IllegalStateException("Phone camera disconnected or another app took it"));close();cleanup();}
            @Override public void onError(CameraDevice camera,int error){device=camera;opening=false;frame.completeExceptionally(new IllegalStateException("Android camera error "+error));close();cleanup();}
            @Override public void onClosed(CameraDevice camera){device=null;opening=false;close();cleanup();}
        };
        @Override public synchronized void close() {
            if(ended)return;ended=true;frame.completeExceptionally(new IllegalStateException("Phone camera capture was canceled"));
            handler.post(this::cleanup);
        }
        // Always on Camera2's handler, after any listener copying Image.Plane buffers.
        private void cleanup() {
            if(session!=null){session.close();session=null;}
            if(device!=null)device.close();
            if(!readerClosed){reader.close();readerClosed=true;}
            // Keep the looper until onOpened/onError and onClosed release even a late open.
            if(!opening&&device==null)released(this);
        }
    }
}
