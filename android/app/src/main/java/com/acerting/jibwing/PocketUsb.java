package com.acerting.jibwing;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.hardware.usb.*;
import android.os.SystemClock;
import android.util.Base64;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Native Pocket 3 UVC video and bounded gimbal control. No firmware or root access. */
final class PocketUsb implements CameraConnection {
    private static final int DEGREE = 3600;
    // Measured on Windows (pocket.py SETTLE_TOLERANCE_DEGREES): the gimbal can settle a few degrees short at steep
    // angles. A motor that stopped this close finished its move; it is not driven on for the last degree.
    private static final int SETTLE_TOLERANCE = 3 * DEGREE, STILL_TOLERANCE = DEGREE / 10, SETTLED_SAMPLES = 3;
    // Before this, a gimbal that has not moved yet may still be starting; after it, standing still short of the
    // target means it met its stop.
    private static final long STALL_MS = 1800;
    // The on-screen stick: degrees a second at full deflection, and how far ahead of the gimbal each update aims so
    // it glides between updates.
    private static final double STEER_PAN_DPS = 90, STEER_TILT_DPS = 60, STEER_LEAD_SECONDS = .35;
    private static final long STEER_TICK_MS = 100;
    private final Object controlLock = new Object(), motionLock = new Object(), frameLock = new Object();
    private final CountDownLatch firstFrame = new CountDownLatch(1);
    private UsbDeviceConnection connection;
    private UsbInterface control, streaming;
    private UsbEndpoint video;
    private int terminal = -1, format = -1, frameIndex = -1;
    private boolean controlClaimed, streamClaimed;
    private volatile boolean closed, moving;
    private volatile long stopGeneration;
    private volatile double steerPan, steerTilt;
    private Thread steering;
    private volatile RuntimeException failure;
    private byte[] latest;
    private long frameAt, frameCount, incompleteCount;
    private Thread reader;

    static UsbDevice device(Context context) {
        UsbDevice found = null;
        for (UsbDevice device : context.getSystemService(UsbManager.class).getDeviceList().values()) {
            if (device.getVendorId() == 0x2ca3 && device.getProductId() == 0x23) {
                if (found != null) throw new IllegalStateException(context.getString(R.string.usb_one_pocket));
                found = device;
            }
        }
        if (found == null) throw new IllegalStateException(context.getString(R.string.usb_no_pocket));
        return found;
    }

    void open(Context context) throws Exception {
        UsbManager manager = context.getSystemService(UsbManager.class);
        UsbDevice device = device(context);
        if (!manager.hasPermission(device)) throw new IllegalStateException("Allow this app to access the Pocket USB device");
        connection = manager.openDevice(device);
        if (connection == null) throw new IllegalStateException("Could not open the Pocket USB connection");
        try {
            for (int i = 0; i < device.getInterfaceCount(); i++) {
                UsbInterface item = device.getInterface(i);
                if (item.getInterfaceClass() == 14 && item.getInterfaceSubclass() == 1) control = item;
                if (item.getInterfaceClass() == 14 && item.getInterfaceSubclass() == 2) streaming = item;
            }
            if (control == null || streaming == null) throw new IllegalStateException("Pocket UVC interfaces are missing");
            for (int i = 0; i < streaming.getEndpointCount(); i++) {
                UsbEndpoint item = streaming.getEndpoint(i);
                if (item.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK && item.getDirection() == UsbConstants.USB_DIR_IN) video = item;
            }
            if (video == null) throw new IllegalStateException("Pocket bulk video endpoint is missing");
            controlClaimed = connection.claimInterface(control, true);
            streamClaimed = connection.claimInterface(streaming, true);
            if (!controlClaimed || !streamClaimed) throw new IllegalStateException("Close other USB camera apps before connecting");
            stopVideoStream();
            if (!connection.setInterface(streaming)) throw new IllegalStateException("Could not initialize the Pocket USB video interface");
            descriptors(connection.getRawDescriptors());
            byte[] probe = get(0x81, 1, streaming.getId(), 26);
            little(probe).putShort(0, (short) 1);
            probe[2] = (byte) format; probe[3] = (byte) frameIndex;
            little(probe).putInt(4, 333333);
            set(1, streaming.getId(), probe);
            probe = get(0x81, 1, streaming.getId(), 26);
            if ((probe[2] & 255) != format || (probe[3] & 255) != frameIndex || little(probe).getInt(4) != 333333)
                throw new IllegalStateException("Pocket did not accept MJPEG 720p30");
            int payloadLimit = little(probe).getInt(22);
            UvcFrames frames = new UvcFrames(payloadLimit, this::received, this::incomplete);
            set(2, streaming.getId(), probe);
            reader = new Thread(() -> read(frames), "Pocket-USB-video");
            reader.start();
            if (!firstFrame.await(4, TimeUnit.SECONDS)) throw new IllegalStateException("Pocket did not deliver a USB video frame within four seconds");
            check();
            if (latest == null) throw new IllegalStateException("Pocket video failed before its first frame");
        } catch (Exception error) {
            try { close(); } catch (Exception cleanup) { error.addSuppressed(cleanup); }
            throw error;
        }
    }

    private static ByteBuffer little(byte[] bytes) { return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN); }

    private void descriptors(byte[] bytes) {
        int currentClass = -1, subclass = -1, currentFormat = -1;
        for (int at = 0; at < bytes.length;) {
            int length = bytes[at] & 255;
            if (length < 2 || at + length > bytes.length) throw new IllegalStateException("Malformed Pocket USB descriptor");
            int type = bytes[at + 1] & 255;
            if (type == 4 && length >= 9) { currentClass = bytes[at + 5] & 255; subclass = bytes[at + 6] & 255; }
            if (type == 0x24 && length >= 3 && currentClass == 14) {
                int subtype = bytes[at + 2] & 255;
                if (subclass == 1 && subtype == 2 && length >= 8 && little(bytes).getShort(at + 4) == 0x0201) terminal = bytes[at + 3] & 255;
                if (subclass == 2 && subtype == 6 && length >= 11) currentFormat = bytes[at + 3] & 255;
                if (subclass == 2 && subtype == 7 && length >= 30
                        && little(bytes).getShort(at + 5) == 1280 && little(bytes).getShort(at + 7) == 720) {
                    boolean thirty = false;
                    for (int item = 26; item + 4 <= length; item += 4) if (little(bytes).getInt(at + item) == 333333) thirty = true;
                    if (!thirty) throw new IllegalStateException("Pocket does not advertise MJPEG 720p30");
                    format = currentFormat; frameIndex = bytes[at + 3] & 255;
                }
            }
            at += length;
        }
        if (terminal < 0 || format < 0 || frameIndex < 0) throw new IllegalStateException("Required Pocket USB camera controls or video format are missing");
    }

    private void received(byte[] jpeg) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        if (options.outWidth != 1280 || options.outHeight != 720) throw new IllegalStateException("Pocket USB image dimensions changed");
        synchronized (frameLock) { latest = jpeg; frameAt = now(); frameCount++; frameLock.notifyAll(); }
        firstFrame.countDown();
    }

    /** A frame lost part of its JPEG on the way; the previous complete one stays, read() ends a lasting stall. */
    private void incomplete() {
        long dropped;
        synchronized (frameLock) { dropped = ++incompleteCount; }
        android.util.Log.w("Jibwing", "Dropped an incomplete Pocket USB frame (" + dropped + " so far)");
    }

    private void read(UvcFrames frames) {
        byte[] buffer = new byte[16384];
        long started = now();
        try {
            while (!closed) {
                int count = connection.bulkTransfer(video, buffer, frames.readLength(), 1000);
                if (closed) return;
                frames.accept(buffer, count);
                synchronized (frameLock) {
                    if (now() - (latest == null ? started : frameAt) > 2500)
                        throw new IllegalStateException("Pocket USB video stopped delivering complete frames");
                }
            }
        } catch (RuntimeException error) { if (!closed) failure = error; }
        finally { firstFrame.countDown(); }
    }

    private static long now() { return SystemClock.elapsedRealtime(); }
    private void check() {
        if (failure != null) throw new IllegalStateException("Pocket USB link failed: " + failure.getMessage(), failure);
        if (closed || connection == null) throw new IllegalStateException("Pocket USB connection is closed");
    }
    private byte[] get(int request, int selector, int index, int size) {
        synchronized (controlLock) {
            check(); byte[] bytes = new byte[size];
            int count = connection.controlTransfer(0xa1, request, selector << 8, index, bytes, size, 1000);
            if (count != size) throw new IllegalStateException("Pocket USB control read failed (" + count + "/" + size + ")");
            return bytes;
        }
    }
    private void set(int selector, int index, byte[] bytes) {
        synchronized (controlLock) {
            check();
            int count = connection.controlTransfer(0x21, 1, selector << 8, index, bytes, bytes.length, 1000);
            if (count != bytes.length) throw new IllegalStateException("Pocket USB control write was not confirmed");
        }
    }
    private int cameraIndex() { return (terminal << 8) | control.getId(); }
    private byte[] pose() { return get(0x81, 0x0d, cameraIndex(), 8); }
    @Override public Map<String,Object> zoom(Double factor) throws Exception {
        if(factor!=null)Zoom.factor(factor);
        synchronized(motionLock) {
            int index=cameraIndex();
            int minimum=Protocol.u16(get(0x82,0x0b,index,2),0),maximum=Protocol.u16(get(0x83,0x0b,index,2),0);
            int step=Protocol.u16(get(0x84,0x0b,index,2),0),current=Protocol.u16(get(0x81,0x0b,index,2),0);
            if(minimum!=100||maximum<minimum||maximum>400||step<1||current<minimum||current>maximum)
                throw new IllegalStateException("Pocket returned an unknown USB zoom range");
            int target=factor==null?current:(int)Math.round(factor*100);boolean changed=target!=current;
            if(target<minimum||target>maximum||(target-minimum)%step!=0)
                throw new IllegalArgumentException("USB zoom supports "+minimum/100.0+".."+maximum/100.0+"x in steps of "+step/100.0);
            if(changed) {
                set(0x0b,index,ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort((short)target).array());
                long deadline=now()+2000;
                while(true) {
                    current=Protocol.u16(get(0x81,0x0b,index,2),0);
                    if(current==target)break;
                    if(now()>=deadline)throw new IllegalStateException("Pocket did not confirm the requested USB zoom; its actual zoom may have changed");
                    Thread.sleep(50);
                }
            }
            return Map.of("factor",current/100.0,"min_factor",minimum/100.0,"max_factor",maximum/100.0,"step_factor",step/100.0,"changed",changed,"state_age_seconds",0.0);
        }
    }
    private void stopVideoStream() {
        // Windows and Linux UVC drivers use CLEAR_FEATURE(HALT) to stop bulk video.
        if (connection.controlTransfer(0x02, 1, 0, video.getAddress(), null, 0, 1000) != 0)
            throw new IllegalStateException("Could not stop the Pocket USB video stream");
    }

    @Override public Map<String,Object> status() {
        check();
        Map<String,Object> result = new HashMap<>();
        result.put("transport", "usb"); result.put("can_record", false);
        result.put("recording", null); result.put("battery_percent", null);
        synchronized (frameLock) {
            double age = (now() - frameAt) / 1000.0;
            if (latest == null || age > 1.5) throw new IllegalStateException("Pocket USB preview is stale");
            result.put("state_age_seconds", age);
            result.put("preview_age_seconds", age); result.put("frames_received", frameCount);
            result.put("incomplete_frames_dropped", incompleteCount);
        }
        // Where the gimbal points (pan 0 its front, lens away from the screen; 180 its selfie side), and how far USB
        // lets it pan: past each stop lies a blind sector the lens cannot reach.
        byte[] at = pose();
        int[] pan = limits(0);
        result.put("pan_degrees", little(at).getInt(0) / (double) DEGREE);
        result.put("tilt_degrees", little(at).getInt(4) / (double) DEGREE);
        result.put("pan_range_degrees", List.of(pan[0] / (double) DEGREE, pan[1] / (double) DEGREE));
        return result;
    }
    byte[] preview() {
        check();
        synchronized (frameLock) {
            if (latest == null || now() - frameAt > 1500) throw new IllegalStateException("Pocket USB preview is stale");
            return latest;
        }
    }
    @Override public Map<String,Object> picture() throws InterruptedException {
        check(); byte[] jpeg; long captured,requested=now();
        synchronized (frameLock) {
            // The first completed frame may have started before the request. Wait for the following one.
            long target=frameCount+2,deadline=now()+2500;
            while(frameCount<target) {
                check();
                if(now()>=deadline)throw new IllegalStateException("Pocket USB did not deliver a new picture");
                frameLock.wait(100);
            }
            jpeg = latest; captured = frameAt;
        }
        String encoded = Base64.encodeToString(jpeg, Base64.NO_WRAP);
        return Map.of("jpeg", encoded, "age_ms", now() - captured,"service_ms",now()-requested);
    }
    @Override public Map<String,Object> recording(boolean value) {
        throw new IllegalStateException("Native microSD recording control is unavailable over this USB connection");
    }
    static boolean reached(int start, int target, int position, int stillSamples) {
        long error = Math.abs((long) target - position);
        // Allow a settled shortfall on long moves while still requiring progress on small nudges.
        long settledTolerance = Math.min(SETTLE_TOLERANCE, Math.abs((long) target - start) / 4);
        return error <= DEGREE / 4 || (stillSamples >= SETTLED_SAMPLES && error <= settledTolerance);
    }
    /** The gimbal stopped short and stays there: it met its mechanical stop (after the motor had time to start). */
    static boolean stalled(long elapsedMs, int stillSamples) {
        return elapsedMs >= STALL_MS && stillSamples >= SETTLED_SAMPLES;
    }
    /** A stalled move that never left its start, more than a degree away from the stop on that side ({low, high}):
     *  the Pocket ignored the target (seen twice right after connecting, 2026-11-28), it did not meet its stop. */
    static boolean ignored(int start, int desired, int position, int[] range) {
        int stop = desired < start ? range[0] : range[1];
        return Math.abs((long) position - start) <= STILL_TOLERANCE && Math.abs((long) stop - start) > DEGREE;
    }

    @Override public Map<String,Object> move(String direction, double seconds, double speed) throws Exception {
        if (!Double.isFinite(seconds) || seconds < .05 || seconds > 2 || !Double.isFinite(speed) || speed < .05 || speed > .4)
            throw new IllegalArgumentException("Camera movement is outside its limits");
        int axis, sign;
        switch (direction) {
            case "left": axis = 0; sign = -1; break;
            case "right": axis = 0; sign = 1; break;
            case "up": axis = 4; sign = 1; break;
            case "down": axis = 4; sign = -1; break;
            default: throw new IllegalArgumentException("Unknown camera direction");
        }
        long generation = stopGeneration;
        synchronized (motionLock) {
            status();
            int start = little(pose()).getInt(axis);
            int desired = DEGREE * ((int) Math.round(start / (double) DEGREE)
                + sign * (int) Math.max(1, Math.round(seconds * speed * 30)));
            // Tilt keeps its verified envelope. Pan goes as far as the Pocket lets USB turn it (-35..215 from its
            // own center, measured 2026-11-28; its joystick turns farther): a step past that stops there, and the
            // result says so with the angle reached.
            if (axis == 4) {
                int[] tilt = limits(4);
                if (desired < tilt[0] || desired > tilt[1]) throw new IllegalArgumentException("Requested tilt exceeds the Pocket's travel");
            }
            Map<String,Object> result = new HashMap<>(drive(direction, axis, start, desired, generation));
            result.put("direction", direction);
            return result;
        }
    }

    /** Points at an absolute direction of the Pocket's body in one call (pan 0 its front, 180 its selfie side; tilt 0
     *  level), axis by axis: sending both at once can overwrite a pending USB command (docs/pocket3.md). A null tilt
     *  turns the pan alone. */
    @Override public Map<String,Object> aim(double panDegrees, Double tiltDegrees) throws Exception {
        if (!Double.isFinite(panDegrees) || tiltDegrees != null && !Double.isFinite(tiltDegrees)) throw new IllegalArgumentException("Aim needs finite angles");
        long generation = stopGeneration;
        synchronized (motionLock) {
            status();
            int[] panRange = limits(0), tiltRange = limits(4);
            int[] targets = {(int) Math.round(panDegrees * DEGREE), tiltDegrees == null ? 0 : (int) Math.round(tiltDegrees * DEGREE)};
            if (targets[0] < panRange[0] || targets[0] > panRange[1]
                || tiltDegrees != null && (targets[1] < tiltRange[0] || targets[1] > tiltRange[1]))
                throw new IllegalArgumentException(String.format(Locale.US,
                    "Over USB the Pocket turns from %.0f to %.0f degrees and tilts from %.0f to %.0f",
                    panRange[0] / (double) DEGREE, panRange[1] / (double) DEGREE, tiltRange[0] / (double) DEGREE, tiltRange[1] / (double) DEGREE));
            boolean limited = false;
            for (int index = 0; index < (tiltDegrees == null ? 1 : 2); index++) {
                int axis = index * 4, start = little(pose()).getInt(axis);
                if (Math.abs((long) targets[index] - start) <= DEGREE / 4) continue;
                limited |= (boolean) drive("aim", axis, start, targets[index], generation).get("limit_reached");
            }
            byte[] at = pose();
            return Map.of("stopped", true, "limit_reached", limited,
                "pan_degrees", little(at).getInt(0) / (double) DEGREE, "tilt_degrees", little(at).getInt(4) / (double) DEGREE);
        }
    }

    /** {low, high} of one axis in arc-seconds; tilt within its verified -65 degree floor. */
    private int[] limits(int axis) {
        int low = little(get(0x82, 0x0d, cameraIndex(), 8)).getInt(axis), high = little(get(0x83, 0x0d, cameraIndex(), 8)).getInt(axis);
        return new int[] {axis == 4 ? Math.max(low, -65 * DEGREE) : low, high};
    }

    /** Moves one axis to the desired angle and waits until it arrives or stops short; the caller holds motionLock. */
    private Map<String,Object> drive(String label, int axis, int start, int desired, long generation) throws InterruptedException {
        if (generation != stopGeneration) throw new IllegalStateException("Camera movement was canceled");
        byte[] target = pose();
        little(target).putInt(axis, desired);
        moving = true;
        try {
            set(0x0d, cameraIndex(), target);
            // About 100 degrees a second; long turns get the time they need.
            long duration = 2000 + Math.abs((long) desired - start) / DEGREE * 12, began = now(), deadline = began + duration;
            int last = Integer.MIN_VALUE, still = 0;
            boolean resent = false;
            while (now() < deadline) {
                Thread.sleep(100);
                if (generation != stopGeneration) throw new IllegalStateException("Camera movement was canceled");
                byte[] reached = pose();
                int at = little(reached).getInt(axis);
                still = Math.abs((long) at - last) <= STILL_TOLERANCE ? still + 1 : 0;
                last = at;
                // The result carries the angles actually reached, short of the request or not.
                boolean arrived = reached(start, desired, at, still);
                boolean stopped = !arrived && stalled(now() - began, still);
                if (stopped && !resent && ignored(start, desired, at, limits(axis))) {
                    // A deliberate single resend: a second refusal stays a stop.
                    android.util.Log.w("Jibwing", String.format(Locale.US,
                        "USB %s move: the Pocket ignored the target %.1f at %.1f degrees; sending it once more", label,
                        desired / (double) DEGREE, at / (double) DEGREE));
                    resent = true;
                    set(0x0d, cameraIndex(), target);
                    still = 0;
                    began = now();
                    deadline = began + duration;
                    continue;
                }
                if (arrived || stopped) {
                    android.util.Log.i("Jibwing", String.format(Locale.US,
                        "USB %s move: %.1f -> %.1f degrees (target %.1f) in %d ms%s%s", label, start / (double) DEGREE,
                        at / (double) DEGREE, desired / (double) DEGREE, now() - began, arrived ? "" : ", stopped short",
                        resent ? ", sent twice" : ""));
                    return Map.of("stopped", true, "limit_reached", !arrived,
                        "pan_degrees", little(reached).getInt(0) / (double) DEGREE,
                        "tilt_degrees", little(reached).getInt(4) / (double) DEGREE);
                }
            }
            throw new IllegalStateException("Pocket did not reach the requested USB framing");
        } finally {
            // A failed/interrupted bounded move must not leave a pending distant target.
            try { if (!closed && failure == null) set(0x0d, cameraIndex(), pose()); }
            finally { moving = false; }
        }
    }

    /** Turns continuously at these rates (-1..1 of full speed; right and up positive) until called with 0, 0: each
     *  tick aims a little ahead of where the gimbal is, so it glides instead of stepping. The person takes the
     *  camera: a move of the model ends. */
    @Override public synchronized void steer(double pan, double tilt) {
        check();
        if (!Double.isFinite(pan) || !Double.isFinite(tilt) || Math.abs(pan) > 1 || Math.abs(tilt) > 1)
            throw new IllegalArgumentException("Steering rates must be within -1..1");
        steerPan = pan; steerTilt = tilt;
        if ((pan != 0 || tilt != 0) && (steering == null || !steering.isAlive())) {
            stopGeneration++;
            steering = new Thread(this::steerLoop, "Pocket-USB-steer");
            steering.start();
        }
    }

    private void steerLoop() {
        try {
            int[] panRange, tiltRange;
            synchronized (motionLock) { panRange = limits(0); tiltRange = limits(4); }
            while (!closed && (steerPan != 0 || steerTilt != 0)) {
                synchronized (motionLock) {
                    byte[] at = pose(), target = at.clone();
                    int pan = little(at).getInt(0) + (int) (steerPan * STEER_PAN_DPS * STEER_LEAD_SECONDS * DEGREE);
                    int tilt = little(at).getInt(4) + (int) (steerTilt * STEER_TILT_DPS * STEER_LEAD_SECONDS * DEGREE);
                    little(target).putInt(0, Math.max(panRange[0], Math.min(panRange[1], pan)));
                    little(target).putInt(4, Math.max(tiltRange[0], Math.min(tiltRange[1], tilt)));
                    moving = true;
                    set(0x0d, cameraIndex(), target);
                }
                Thread.sleep(STEER_TICK_MS);
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException error) {
            // A control write that fails here is the USB link failing: the session ends with it.
            if (!closed && failure == null) failure = error;
        } finally {
            synchronized (motionLock) {
                try { if (!closed && failure == null) set(0x0d, cameraIndex(), pose()); }
                finally { moving = false; }
            }
        }
    }
    @Override public void stop() {
        stopGeneration++;
        steerPan = steerTilt = 0;
        if (moving) set(0x0d, cameraIndex(), pose());
    }
    @Override public void close() throws Exception {
        if (closed) return;
        try { if (moving && failure == null) stop(); }
        finally {
            closed = true;
            try { if (reader != null) reader.join(2000); }
            finally {
                if (connection != null) {
                    try { if (streamClaimed) stopVideoStream(); }
                    finally {
                        if (streamClaimed) connection.releaseInterface(streaming);
                        if (controlClaimed) connection.releaseInterface(control);
                        connection.close();
                    }
                }
            }
        }
    }
}
