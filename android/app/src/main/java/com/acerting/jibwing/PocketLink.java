package com.acerting.jibwing;

import android.net.Network;
import android.os.SystemClock;
import org.json.JSONObject;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** All timing and gimbal stops happen next to the camera, independently of cellular latency. */
final class PocketLink implements CameraConnection,NativeTracking {
    private final Object sendLock=new Object(),stateLock=new Object(),actionLock=new Object();
    private final Map<Integer,ArrayBlockingQueue<Protocol.Message>> waiters=new ConcurrentHashMap<>();
    private final Protocol.VideoAssembler video=new Protocol.VideoAssembler();
    private final Protocol.CommandWindow commands=new Protocol.CommandWindow();
    private final PreviewDecoder decoder=new PreviewDecoder();
    private final int session=0x1000+new Random().nextInt(0xd000),base=(0x1000+new Random().nextInt(0xd000))&0xfff8;
    private int linkSequence=0,dataSequence=0,messageSequence=0xa000,count=0;
    private final int[] cursors={0,base,base};
    private volatile boolean closed,ready,ownsRecording;
    private volatile long stopGeneration;
    // Full deflection of the on-screen stick: the fastest stick value a model move may use.
    private static final double STEER_MAX=.4;
    // Measured over Wi-Fi on 2026-11-28: the stick turns the pan from -48 to 225 degrees and the
    // tilt from -55 to 110 (aim stops at straight up), in portrait and in landscape alike. Its speed is not fixed: a
    // full stick turned about 23 degrees a second in portrait and 50 in landscape; the slower one bounds the timings.
    static final double PAN_LOW=-48,PAN_HIGH=225,TILT_LOW=-55,TILT_HIGH=90,STICK_TILT_HIGH=110,DEGREES_PER_STICK_SECOND=22;
    // Aim: done within half a degree. The stick slows down over the last 30 degrees, never below a crawl that still
    // moves; the gimbal glides on after the stick lets go (up to 8 degrees past in landscape), so once it comes to
    // rest a few corrections bring it back. The Pocket's own recenter lands within a degree.
    private static final double AIM_TOLERANCE=.5,AIM_SLOWDOWN_DEGREES=30,AIM_MIN_STICK=.06,RECENTER_TOLERANCE=1;
    private static final int AIM_CORRECTIONS=3,SETTLED_REPORTS=3;
    // An axis that has not moved a third of a degree for this long met its stop; a glide ends within the settle time.
    private static final long AIM_STALL_MS=1500,SETTLE_MS=1500;
    // The Pocket's own recenter reaches 0, 0 from pans within this (verified from 90 and -48 degrees).
    private static final double RECENTER_FROM_DEGREES=90;
    private volatile Attitude attitude;
    private long attitudeSequence;
    private final Tracking tracking=new Tracking();
    private volatile Tracking.Subject subject;
    private volatile boolean ownsTracking;
    private int trackingId;
    private final Map<String,CameraProperties.Report> properties=new HashMap<>();
    private static final class Attitude {
        final double[] angles;final long at,sequence;
        Attitude(double[] angles,long at,long sequence){this.angles=angles;this.at=at;this.sequence=sequence;}
    }
    private volatile double steerPan,steerTilt;
    private Thread steering;
    private volatile Exception failure;
    private volatile Map<String,Object> state;
    private volatile long stateAt,lastVideo;
    private volatile Integer battery;
    private Socket tcp;
    private DatagramSocket udp;
    private Thread worker;

    void open(Network network) throws Exception {
        try {
            InetAddress host=InetAddress.getByName("192.168.2.1");
            tcp=new Socket();network.bindSocket(tcp);tcp.connect(new InetSocketAddress(host,7001),3000);
            tcp.getOutputStream().write(new Protocol.Message(2,7,0x8092,0x40,7,0x45,Protocol.PAIR).encode());
            udp=new DatagramSocket(null);network.bindSocket(udp);udp.setReceiveBufferSize(2*1024*1024);
            udp.bind(new InetSocketAddress(0));udp.connect(host,9004);udp.setSoTimeout(10);
            worker=new Thread(this::run,"Pocket-WiFi");worker.start();
            long deadline=now()+12000;
            while(!ready||state==null||!Double.isFinite(decoder.ageSeconds())) {
                check();
                if(state!=null&&((Number)state.get("capture_mode")).intValue()==0x23)
                    throw new IllegalStateException("Unplug the computer USB cable and select Video mode on the Pocket");
                if(now()>deadline)throw new IllegalStateException("Pocket did not supply a preview and recording state");
                Thread.sleep(25);
            }
        } catch(Exception error) {try{close();}catch(Exception cleanup){error.addSuppressed(cleanup);}throw error;}
    }
    static long now(){return SystemClock.elapsedRealtime();}
    private void check() {
        if(failure!=null)throw new IllegalStateException("Pocket link failed: "+failure.getMessage(),failure);
        if(closed)throw new IllegalStateException("Pocket link is closed");
    }
    private void link(int kind,byte[] payload) throws Exception {
        synchronized(sendLock) {byte[] packet=Protocol.packet(kind,session,linkSequence,payload);udp.send(new DatagramPacket(packet,packet.length));linkSequence=(linkSequence+8)&0xffff;}
    }
    private int message(Protocol.Message message) throws Exception {
        synchronized(sendLock) {
            byte[] body=message.encode();
            byte[] payload=Protocol.buffer(body.length+12).putShort((short)(dataSequence-8)).putShort((short)dataSequence)
                .putInt(0).put((byte)count++).put((byte)1).putShort((short)0).put(body).array();
            byte[] packet=Protocol.packet(5,session,dataSequence,payload);commands.remember(dataSequence,packet,now());
            udp.send(new DatagramPacket(packet,packet.length));
            int sent=dataSequence;dataSequence=(dataSequence+8)&0xffff;return sent;
        }
    }
    private int nextSequence(){synchronized(sendLock){int result=messageSequence;messageSequence=(result+1)&0xffff;return result;}}
    private int send(int set,int id,byte[] payload,int receiver,int flags) throws Exception {
        check();return message(new Protocol.Message(2,receiver,nextSequence(),flags,set,id,payload));
    }
    private void neutral() throws Exception {
        int sequence=send(4,1,Protocol.stick(0,0),4,0);long deadline=now()+700;
        while(true) {
            check();synchronized(sendLock){if(!commands.contains(sequence))return;}
            if(now()>=deadline)throw new IllegalStateException("Pocket did not confirm the gimbal stop packet");
            Thread.sleep(25);
        }
    }
    private byte[] request(int set,int id,byte[] payload,int receiver) throws Exception {
        int sequence=nextSequence();ArrayBlockingQueue<Protocol.Message> queue=new ArrayBlockingQueue<>(1);waiters.put(sequence,queue);
        try {
            check();message(new Protocol.Message(2,receiver,sequence,0x40,set,id,payload));long deadline=now()+5000;
            while(now()<deadline) {
                check();Protocol.Message response=queue.poll(100,TimeUnit.MILLISECONDS);
                if(response==null)continue;
                if(response.set!=set||response.id!=id||response.sender!=receiver)throw new IllegalStateException("Mismatched camera response");
                if(response.payload.length==0||response.payload[0]!=0)throw new IllegalStateException("Camera refused the command");
                return response.payload;
            }
            throw new IllegalStateException("Camera did not acknowledge the command; its outcome is uncertain");
        } finally {waiters.remove(sequence);}
    }
    private byte[] receive() throws Exception {
        byte[] bytes=new byte[65535];DatagramPacket packet=new DatagramPacket(bytes,bytes.length);udp.receive(packet);
        return Arrays.copyOf(bytes,packet.getLength());
    }
    private void handshake() throws Exception {
        link(0,Protocol.handshake(base));long deadline=now()+3000;boolean accepted=false;
        while(now()<deadline&&!closed) {
            byte[] packet;try{packet=receive();}catch(SocketTimeoutException wait){continue;}
            Protocol.validatePacket(packet);if(Protocol.u16(packet,2)!=session)continue;
            int kind=packet[6]&255;
            if(kind==0)accepted=true;
            else if(accepted&&kind==1&&packet.length>=34){linkSequence=(base+8)&0xffff;dataSequence=(Protocol.u16(packet,8)+8)&0xffff;return;}
        }
        throw new IllegalStateException("Pocket Wi-Fi handshake timed out");
    }
    private void run() {
        try {
            handshake();link(4,Protocol.ack(cursors[0],cursors[1],cursors[2]));
            send(0,0x81,Protocol.APP_INFO,0x48,0x80);send(0,0x88,Protocol.PRESENCE,0x28,0x40);
            send(3,0xda,Protocol.hex("05ffffffff"),3,0x40);send(4,0x50,Protocol.hex("010405"),4,0x40);
            send(2,0x68,new byte[]{8},1,0x40);send(9,0xa8,new byte[]{0,4,2,0,0,0,0,0,0,0},8,0x40);
            ready=true;long ackAt=now(),presenceAt=now(),packetAt=now(),unitAt=now();
            while(!closed) {
                long at=now();
                if(at-ackAt>=25){
                    link(4,Protocol.ack(cursors[0],cursors[1],cursors[2]));
                    synchronized(sendLock){for(byte[] pending:commands.due(at))udp.send(new DatagramPacket(pending,pending.length));}
                    ackAt=at;
                }
                if(at-presenceAt>=1000){send(0,0x88,Protocol.PRESENCE,0x28,0x40);send(4,0x50,Protocol.hex("010405"),4,0x40);presenceAt=at;}
                if(at-packetAt>3000)throw new IllegalStateException("Pocket telemetry stopped");
                byte[] packet;try{packet=receive();}catch(SocketTimeoutException wait){continue;}
                Protocol.validatePacket(packet);if(Protocol.u16(packet,2)!=session)continue;packetAt=at;
                int kind=packet[6]&255,sequence=Protocol.u16(packet,4);byte[] payload=Arrays.copyOfRange(packet,8,packet.length);
                if(kind==2) {
                    if(payload.length>=16&&payload[12]==0&&payload[13]==0&&payload[14]==1&&(payload[15]&255)==255)unitAt=at;
                    cursors[0]=sequence;lastVideo=at;byte[] unit=video.feed(sequence,payload);if(unit!=null)decoder.feed(unit,unitAt);continue;
                }
                if(kind==1&&payload.length>=26) {
                    if(at-lastVideo>500)cursors[0]=Protocol.u16(payload,2);
                    cursors[1]=Protocol.u16(payload,10);cursors[2]=Protocol.u16(payload,18);
                    synchronized(sendLock){commands.acknowledge(cursors[2]);}
                } else if(kind==3)cursors[1]=sequence;
                for(Protocol.Message incoming:new Protocol.Reader().feed(payload)) {
                    if((incoming.flags&0xc0)==0x40) {
                        byte[] reply=incoming.set==0&&incoming.id==0x81?Protocol.APP_INFO:
                            incoming.set==0&&incoming.id==0x88&&incoming.payload.length>0&&incoming.payload[0]==0x19?Protocol.hex("1a00000000"):new byte[]{0};
                        message(new Protocol.Message(2,incoming.sender,incoming.sequence,0x80,incoming.set,incoming.id,reply));
                    }
                    if((incoming.flags&0x80)!=0){ArrayBlockingQueue<Protocol.Message> waiter=waiters.get(incoming.sequence);if(waiter!=null)waiter.offer(incoming);}
                    synchronized(stateLock) {
                        if(incoming.set==2&&incoming.id==0x80){state=Protocol.state(incoming.payload);stateAt=at;}
                        else if(incoming.set==4&&incoming.id==5){attitude=new Attitude(Protocol.attitude(incoming.payload),at,++attitudeSequence);}
                        else if(incoming.set==2&&incoming.id==0x89){subject=new Tracking.Subject(incoming.payload,at);}
                        else if(incoming.set==0&&incoming.id==0x99){CameraProperties.Report topic=CameraProperties.topic(incoming.payload,at);if(topic!=null)properties.put(topic.name,topic);}
                        else if(incoming.set==0x0d&&incoming.id==2&&incoming.payload.length>=21)battery=incoming.payload[20]&255;
                        stateLock.notifyAll();
                    }
                }
            }
        } catch(Exception error){if(!closed)failure=error;}
    }
    Boolean recordingForVoice() {
        Map<String,Object> snapshot=state;
        if(snapshot==null)return null;
        if(Boolean.TRUE.equals(snapshot.get("recording")))return true;
        if(Boolean.TRUE.equals(snapshot.get("transitioning"))||Boolean.TRUE.equals(snapshot.get("storing")))return null;
        return (Boolean)snapshot.get("recording");
    }

    @Override public Map<String,Object> status() {
        check();
        synchronized(stateLock) {
            if(state==null||now()-stateAt>1500)throw new IllegalStateException("Pocket recording state is stale");
            Map<String,Object> result=new HashMap<>(state);result.put("state_age_seconds",(now()-stateAt)/1000.0);
            double age=decoder.ageSeconds();result.put("preview_age_seconds",Double.isFinite(age)?age:null);
            result.put("battery_percent",battery);result.put("frames_received",decoder.frames());result.put("dropped_video_frames",video.dropped);
            result.put("retransmitted_command_packets",commands.retransmissions);result.put("transport","wifi");result.put("can_record",true);
            // Where the gimbal points (pan 0 its front, lens away from the screen; 180 its selfie side), while its own
            // report is fresh, and how far it can pan: past each stop lies a blind sector the lens cannot reach.
            Attitude report=attitude;
            if(report!=null&&now()-report.at<=ATTITUDE_FRESH_MS){result.put("pan_degrees",report.angles[0]);result.put("tilt_degrees",report.angles[1]);}
            result.put("pan_range_degrees",List.of(PAN_LOW,PAN_HIGH));
            return result;
        }
    }
    private static final long ATTITUDE_FRESH_MS=700;
    /** {pan, tilt} from the gimbal's own report, which arrives about ten times a second. */
    private double[] angles() {
        return angleReport().angles;
    }
    private Attitude angleReport() {
        check();
        Attitude at=attitude;
        if(at==null||now()-at.at>ATTITUDE_FRESH_MS)throw new IllegalStateException("The Pocket stopped reporting where its gimbal points");
        return at;
    }
    @Override public Map<String,Object> picture() throws InterruptedException {
        check();Map<String,Object> result=new HashMap<>(decoder.picture());result.remove("captured_at_ms");return result;
    }
    byte[] preview(){check();return decoder.preview();}
    private Map<String,CameraProperties.Report> readProperties(String[] topics) throws Exception {
        long requested=now();Map<String,CameraProperties.Report> previous=new HashMap<>();
        synchronized(stateLock){for(String topic:topics)previous.put(topic,properties.get(topic));}
        for(String topic:topics)request(0,0x99,CameraProperties.subscribe(topic),0x28);
        synchronized(stateLock) {
            while(true) {
                check();boolean complete=true;
                for(String topic:topics)if(properties.get(topic)==previous.get(topic))complete=false;
                if(complete)break;
                if(now()-requested>3000)throw new IllegalStateException("Pocket did not report fresh camera properties");
                stateLock.wait(50);
            }
            Map<String,CameraProperties.Report> result=new HashMap<>();
            for(String topic:topics) {
                CameraProperties.Report report=properties.get(topic);
                if(now()-report.at>1500)throw new IllegalStateException("Pocket camera property status is stale");
                result.put(topic,report);
            }
            return result;
        }
    }
    Map<String,Object> settings() throws Exception {
        return settings(null);
    }
    private Map<String,Object> settings(String expectedExposure) throws Exception {
        synchronized(actionLock) {
            Map<String,CameraProperties.Report> reports=readProperties(CameraSettings.TOPICS);
            Map<String,Object> result=CameraSettings.decode(reports);
            if(expectedExposure!=null&&!expectedExposure.equals(result.get("exposure_mode"))) {
                // Wait for the new exposure mode before querying mode-dependent selections.
                result.put("selected_iso",null);result.put("selected_shutter",null);
            } else {
                byte[] iso=request(2,0x2b,new byte[0],1);
                byte[] shutter="manual".equals(result.get("exposure_mode"))?request(2,0x29,new byte[0],1):null;
                result.putAll(CameraSettings.selections(iso,shutter));
            }
            Map<String,Object> state=status();
            double age=((Number)state.get("state_age_seconds")).doubleValue();
            for(CameraProperties.Report report:reports.values())age=Math.max(age,(now()-report.at)/1000.0);
            if(age>1.5)throw new IllegalStateException("Pocket recording settings are stale");
            for(String key:new String[]{"capture_mode","recording","transitioning","storing"})result.put(key,state.get(key));
            result.put("state_age_seconds",age);return result;
        }
    }
    Map<String,Object> setSetting(String name,String value,Runnable beforeWrite) throws Exception {
        CameraSettings.Command command=CameraSettings.command(name,value);
        synchronized(actionLock) {
            Map<String,Object> current=settings();CameraSettings.requireWritable(current,name,value);
            boolean changed=!value.equals(CameraSettings.selected(current,name));
            if(changed) {
                if(beforeWrite!=null)beforeWrite.run();
                tracking.invalidate();request(2,command.id,command.payload,1);long deadline=now()+3000;
                while(true) {
                    current=settings(name.equals("exposure_mode")?value:null);
                    if(CameraSettings.confirmed(current,name,value))break;
                    if(now()>=deadline)throw new IllegalStateException("Pocket did not confirm the requested setting; its actual settings may have changed");
                    synchronized(stateLock){stateLock.wait(50);}
                }
            }
            current.put("setting",name);current.put("value",value);current.put("changed",changed);return current;
        }
    }
    @Override public Map<String,Object> zoom(Double factor) throws Exception {
        if(factor!=null)Zoom.factor(factor);
        synchronized(actionLock) {
            readProperties(Zoom.TOPICS);
            int current;double maximum;
            synchronized(stateLock) {
                if(now()-properties.get(Zoom.TOPICS[0]).at>1500||now()-properties.get(Zoom.TOPICS[1]).at>1500)
                    throw new IllegalStateException("Pocket zoom or video format status is stale");
                maximum=Zoom.limit(((Number)status().get("capture_mode")).intValue(),properties.get(Zoom.TOPICS[1]).data[0]&255);
                current=Zoom.position(properties.get(Zoom.TOPICS[0]).data);
            }
            if(factor!=null&&factor>maximum)throw new IllegalArgumentException("Zoom is limited to "+maximum+"x at the current resolution");
            int target=factor==null?current:(int)Math.round(factor*Zoom.UNITS);boolean changed=target!=current;
            if(changed) {
                tracking.invalidate();long sent=now();CameraProperties.Report previous;
                synchronized(stateLock){previous=properties.get(Zoom.TOPICS[0]);}
                request(2,0xb8,Zoom.command(target),1);
                synchronized(stateLock) {
                    while(true) {
                        check();CameraProperties.Report report=properties.get(Zoom.TOPICS[0]);current=Zoom.position(report.data);
                        if(report!=previous&&current==target) {
                            if(now()-report.at>1500)throw new IllegalStateException("Pocket zoom confirmation is stale; its actual zoom may have changed");
                            break;
                        }
                        if(now()-sent>3000)throw new IllegalStateException("Pocket did not confirm the requested zoom; its actual zoom may have changed");
                        stateLock.wait(50);
                    }
                }
            }
            synchronized(stateLock) {
                CameraProperties.Report lens=properties.get(Zoom.TOPICS[0]),format=properties.get(Zoom.TOPICS[1]);
                Map<String,Object> state=status();maximum=Zoom.limit(((Number)state.get("capture_mode")).intValue(),format.data[0]&255);
                current=Zoom.position(lens.data);
                double age=Math.max(Math.max(0,now()-Math.min(lens.at,format.at))/1000.0,((Number)state.get("state_age_seconds")).doubleValue());
                if(age>1.5)throw new IllegalStateException("Pocket zoom or video format confirmation is stale; its actual zoom may have changed");
                if(factor!=null&&current!=target)throw new IllegalStateException("Pocket zoom changed before confirmation; read its current value");
                if(current>maximum*Zoom.UNITS)throw new IllegalStateException("Pocket zoom and current video format disagree; read the current values again");
                return Map.of("factor",current/(double)Zoom.UNITS,"min_factor",1.0,"max_factor",maximum,"changed",changed,"state_age_seconds",age);
            }
        }
    }
    @Override public Map<String,Object> trackingView() throws Exception {
        synchronized(actionLock) {
            if(steering!=null&&steering.isAlive())throw new IllegalStateException("Release the manual camera stick before choosing a tracking target");
            Map<String,Object> result=new HashMap<>(picture());result.put("view_id",tracking.issue(now()));return result;
        }
    }
    @Override public Map<String,Object> trackingStatus() throws Exception {
        return trackingReport().state;
    }
    @Override public Map<String,Object> trackingObservation() throws Exception {
        synchronized(actionLock) {
            check();Map<String,Object> result=new HashMap<>(decoder.picture());long pictured=((Number)result.remove("captured_at_ms")).longValue();
            TrackingReport report=trackingReport();
            if(report.subject==null)throw new IllegalStateException("The Pocket did not report its tracking subject");
            result.putAll(report.state);
            result.put("image_state_skew_ms",Tracking.observationSkew(pictured,report.subject.at));
            result.put("age_ms",now()-pictured);
            return result;
        }
    }
    @Override public Map<String,Object> selfieTracking(Boolean enabled) throws Exception {
        if(enabled==null)return Map.of("enabled",Tracking.selfieState(request(2,0x8e,Tracking.selfieParameter(null),1)),"changed",false);
        synchronized(actionLock) {
            boolean current=Tracking.selfieState(request(2,0x8e,Tracking.selfieParameter(null),1));
            boolean changed=enabled!=null&&current!=enabled;
            if(changed) {
                tracking.invalidate();request(2,0x8e,Tracking.selfieParameter(enabled),1);
                current=Tracking.selfieState(request(2,0x8e,Tracking.selfieParameter(null),1));
                if(current!=enabled)throw new IllegalStateException("Pocket did not confirm the requested FT (Selfie) setting; check it on the camera");
            }
            return Map.of("enabled",current,"changed",changed);
        }
    }
    private static final class TrackingReport {
        final Map<String,Object> state;final Tracking.Subject subject;
        TrackingReport(byte[] reply,Tracking.Subject subject){this.subject=subject;state=Tracking.state(reply,subject,now());}
    }
    private TrackingReport trackingReport() throws Exception {
        byte[] reply=request(2,0xa5,new byte[]{0},1);return new TrackingReport(reply,subject);
    }
    @Override public Map<String,Object> startTracking(String viewId,java.util.List<?> box,Runnable beforeWrite) throws Exception {
        long generation=stopGeneration;
        synchronized(actionLock) {
            if(steering!=null&&steering.isAlive())throw new IllegalStateException("Release the manual camera stick before choosing a tracking target");
            int target=trackingId%65535+1;byte[] payload=Tracking.selection(target,box);
            if(generation!=stopGeneration)throw new IllegalStateException("Tracking selection was canceled");
            tracking.require(viewId,now());
            if((boolean)trackingStatus().get("active"))throw new IllegalStateException("Native tracking is already active; stop it before choosing another subject");
            if(generation!=stopGeneration)throw new IllegalStateException("Tracking selection was canceled");
            if(beforeWrite!=null)beforeWrite.run();
            tracking.consume(viewId,now());
            trackingId=target;ownsTracking=true;subject=null;
            try {
                request(2,0xa6,payload,1);long deadline=now()+2000;boolean confirmed=false;Tracking.Subject after=null;
                while(now()<deadline) {
                    if(generation!=stopGeneration)throw new IllegalStateException("Tracking selection was canceled");
                    TrackingReport report=trackingReport();Map<String,Object> state=report.state;
                    if(generation!=stopGeneration)throw new IllegalStateException("Tracking selection was canceled");
                    if((boolean)state.get("active")&&((Number)state.get("target_id")).intValue()==target) {
                        if(!confirmed){confirmed=true;after=report.subject;}
                        else if(report.subject!=after&&(boolean)state.get("subject_visible"))return state;
                    }
                    Thread.sleep(50);
                }
                throw new IllegalStateException("Pocket did not confirm a visible tracking target; selection was cleared");
            }catch(Exception error){
                try{clearTracking();}catch(Exception cleanup){
                    IllegalStateException uncertain=new IllegalStateException("Native tracking outcome is uncertain; stop it on the Pocket",cleanup);
                    uncertain.addSuppressed(error);throw uncertain;
                }
                throw error;
            }
        }
    }
    private Map<String,Object> clearTracking() throws Exception {
        tracking.invalidate();request(2,0xa6,new byte[21],1);long deadline=now()+2000;Map<String,Object> state;
        while(true) {
            state=trackingStatus();if(!(boolean)state.get("active"))break;
            if(now()>=deadline)throw new IllegalStateException("Pocket did not confirm that native tracking stopped; stop it on the camera");
            Thread.sleep(50);
        }
        ownsTracking=false;return state;
    }
    @Override public Map<String,Object> stopTracking(Integer targetId) throws Exception {
        stopGeneration++;synchronized(actionLock){
            if(targetId!=null) {
                Map<String,Object> state=trackingStatus();
                if((boolean)state.get("active")&&((Number)state.get("target_id")).intValue()!=targetId) {
                    ownsTracking=false;state.put("selection_replaced",true);return state;
                }
            }
            return clearTracking();
        }
    }
    private void manualMotion() throws Exception {
        tracking.invalidate();if((boolean)trackingStatus().get("active"))clearTracking();
    }
    @Override public Map<String,Object> recording(boolean value) throws Exception {
        synchronized(actionLock) {
            Map<String,Object> before=status();
            if((boolean)before.get("transitioning")||(boolean)before.get("storing"))throw new IllegalStateException("Pocket is still saving or changing recording state");
            if((boolean)before.get("recording")==value)return before;
            if(value&&(((Number)before.get("capture_mode")).intValue()!=1||((Number)before.get("total_mb")).longValue()==0||((Number)before.get("remaining_seconds")).longValue()<5))
                throw new IllegalStateException("Select Video mode and insert a microSD card with free space");
            if(value)ownsRecording=true;
            long sent=now();request(2,2,new byte[]{(byte)(value?1:0)},1);
            while(now()-sent<5000) {
                Map<String,Object> current=status();
                if(stateAt>sent&&(boolean)current.get("recording")==value&&!(boolean)current.get("transitioning")&&!(boolean)current.get("storing")) {
                    if(!value)ownsRecording=false;return current;
                }
                Thread.sleep(25);
            }
            throw new IllegalStateException("Camera accepted the command but did not confirm recording state");
        }
    }
    @Override public Map<String,Object> move(String direction,double seconds,double speed) throws Exception {
        if(!Double.isFinite(seconds)||seconds<.05||seconds>2||!Double.isFinite(speed)||speed<.05||speed>.4)
            throw new IllegalArgumentException("Camera move is outside the allowed limits");
        double pan=0,tilt=0;
        switch(direction){case "left":pan=-speed;break;case "right":pan=speed;break;case "up":tilt=speed;break;case "down":tilt=-speed;break;default:throw new IllegalArgumentException("Unknown direction");}
        long generation=stopGeneration;
        synchronized(actionLock) {
            if(generation!=stopGeneration)throw new IllegalStateException("Camera movement was canceled");
            manualMotion();
            status();int axis=pan!=0?0:1;double start=angles()[axis];long deadline=now()+(long)(seconds*1000);
            try {
                while(now()<deadline&&generation==stopGeneration){send(4,1,Protocol.stick(pan,tilt),4,0);Thread.sleep(Math.min(50,Math.max(1,deadline-now())));}
            } finally {neutral();}
            // The gimbal glides on after the stick lets go: the result tells where it came to rest.
            settle(axis,generation);
            double[] at=angles();
            Map<String,Object> result=new HashMap<>();
            result.put("stopped",true);result.put("direction",direction);result.put("seconds",seconds);
            result.put("pan_degrees",at[0]);result.put("tilt_degrees",at[1]);
            // A step of a few degrees that did not move at all stood at the stop on that side. A smaller step moves
            // too little to tell anywhere, so for it the angle must also be by that stop.
            double stop=axis==0?(pan<0?PAN_LOW:PAN_HIGH):(tilt<0?TILT_LOW:STICK_TILT_HIGH);
            result.put("limit_reached",Math.abs(at[axis]-start)<1
                &&(seconds*speed*DEGREES_PER_STICK_SECOND>=2||Math.abs(at[axis]-stop)<=2));
            android.util.Log.i("Jibwing",String.format(Locale.US,"Wi-Fi %s move: %.1f -> %.1f degrees",direction,start,at[axis]));
            return result;
        }
    }
    /** Points at an absolute direction of the Pocket's body (pan 0 its front, 180 its selfie side; tilt 0 level),
     *  steering each axis by the gimbal's own angle report; a null tilt turns the pan alone. Its front, level, from the
     *  front half uses the Pocket's own recenter, under a second: from behind (199 degrees, 2026-11-28) it recenters
     *  to its selfie side, 180, so a turn back from there is steered. */
    @Override public Map<String,Object> aim(double panDegrees,Double tiltDegrees) throws Exception {
        if(!Double.isFinite(panDegrees)||tiltDegrees!=null&&!Double.isFinite(tiltDegrees))throw new IllegalArgumentException("Aim needs finite angles");
        if(panDegrees<PAN_LOW||panDegrees>PAN_HIGH||tiltDegrees!=null&&(tiltDegrees<TILT_LOW||tiltDegrees>TILT_HIGH))
            throw new IllegalArgumentException(String.format(Locale.US,"Over Wi-Fi the Pocket turns from %.0f to %.0f degrees and tilts from %.0f to %.0f",
                PAN_LOW,PAN_HIGH,TILT_LOW,TILT_HIGH));
        long generation=stopGeneration;
        synchronized(actionLock) {
            if(generation!=stopGeneration)throw new IllegalStateException("Camera movement was canceled");
            manualMotion();status();boolean limited=false;
            if(panDegrees==0&&tiltDegrees!=null&&tiltDegrees==0&&Math.abs(angles()[0])<=RECENTER_FROM_DEGREES)recenter(generation);
            else for(int axis=0;axis<(tiltDegrees==null?1:2);axis++)limited|=steerTo(axis,axis==0?panDegrees:tiltDegrees,generation);
            double[] at=angles();
            android.util.Log.i("Jibwing",String.format(Locale.US,"Wi-Fi aim: %.1f, %s -> %.1f, %.1f degrees%s",panDegrees,
                tiltDegrees==null?"tilt kept":String.format(Locale.US,"%.1f",tiltDegrees),at[0],at[1],limited?", stopped short":""));
            return Map.of("stopped",true,"limit_reached",limited,"pan_degrees",at[0],"tilt_degrees",at[1]);
        }
    }
    private void recenter(long generation) throws Exception {
        if(generation!=stopGeneration)throw new IllegalStateException("Camera movement was canceled");
        request(4,0x4c,Protocol.hex("fe08"),4);
        long deadline=now()+4000;
        while(true) {
            if(generation!=stopGeneration)throw new IllegalStateException("Camera movement was canceled");
            double[] at=angles();
            if(Math.abs(at[0])<=RECENTER_TOLERANCE&&Math.abs(at[1])<=RECENTER_TOLERANCE)return;
            if(now()>deadline)throw new IllegalStateException("The Pocket accepted recentering but did not get there");
            Thread.sleep(50);
        }
    }
    /** Turns one axis (0 pan, 1 tilt) to the target by its reported angle, correcting a glide past it once the gimbal
     *  comes to rest; true when it stopped short at a stop. The result carries wherever it settled. */
    private boolean steerTo(int axis,double target,long generation) throws Exception {
        long deadline=now()+3000+(long)(Math.abs(target-angles()[axis])/DEGREES_PER_STICK_SECOND*1500);
        for(int pass=0;;pass++) {
            boolean stopped=drive(axis,target,generation,deadline);
            double at=settle(axis,generation);
            if(stopped||Math.abs(target-at)<=AIM_TOLERANCE||pass==AIM_CORRECTIONS)return stopped;
        }
    }
    /** Steers until the reported angle is within tolerance; true when the axis stood still short of it (a stop). */
    private boolean drive(int axis,double target,long generation,long deadline) throws Exception {
        double moved=angles()[axis];long progressAt=now();
        try {
            while(true) {
                if(generation!=stopGeneration)throw new IllegalStateException("Camera movement was canceled");
                double at=angles()[axis],error=target-at;
                if(Math.abs(error)<=AIM_TOLERANCE)return false;
                if(Math.abs(at-moved)>.3){moved=at;progressAt=now();}
                else if(now()-progressAt>AIM_STALL_MS)return true;
                if(now()>deadline)throw new IllegalStateException("The Pocket did not reach the requested direction");
                double rate=aimStick(error);
                send(4,1,axis==0?Protocol.stick(rate,0):Protocol.stick(0,rate),4,0);
                Thread.sleep(50);
            }
        } finally {neutral();}
    }
    /** Waits for the gimbal to stop gliding after the stick let go (its reports, ten a second, stop changing);
     *  returns where the axis came to rest. */
    private double settle(int axis,long generation) throws Exception {
        if(generation!=stopGeneration)throw new IllegalStateException("Camera movement was canceled");
        Attitude last=angleReport();int still=0;long until=now()+SETTLE_MS;
        while(still<SETTLED_REPORTS&&now()<until) {
            Thread.sleep(100);
            if(generation!=stopGeneration)throw new IllegalStateException("Camera movement was canceled");
            Attitude at=angleReport();
            if(at.sequence==last.sequence)continue;
            still=Math.abs(at.angles[axis]-last.angles[axis])<=.1?still+1:0;last=at;
        }
        if(still<SETTLED_REPORTS)throw new IllegalStateException("The Pocket did not confirm that its gimbal settled");
        return last.angles[axis];
    }
    /** The stick for an aim this many degrees away: full until the last stretch, then slower, never stalled. */
    static double aimStick(double error) {
        return Math.copySign(Math.max(AIM_MIN_STICK,Math.min(1,Math.abs(error)/AIM_SLOWDOWN_DEGREES)),error);
    }
    /** The person takes the camera with the on-screen stick: a model move ends, the stick turns it until released. */
    @Override public synchronized void steer(double pan,double tilt) {
        if(!Double.isFinite(pan)||!Double.isFinite(tilt)||Math.abs(pan)>1||Math.abs(tilt)>1)throw new IllegalArgumentException("Steering rates must be within -1..1");
        steerPan=pan;steerTilt=tilt;
        if((pan!=0||tilt!=0)&&(steering==null||!steering.isAlive())){stopGeneration++;steering=new Thread(this::steerLoop,"Pocket-Wifi-steer");steering.start();}
    }
    private void steerLoop() {
        try {
            synchronized(actionLock){manualMotion();}
            while(!closed&&(steerPan!=0||steerTilt!=0)){
                synchronized(actionLock){send(4,1,Protocol.stick(steerPan*STEER_MAX,steerTilt*STEER_MAX),4,0);}
                Thread.sleep(50);
            }
        } catch(InterruptedException stopped){Thread.currentThread().interrupt();}
        catch(Exception error){if(!closed&&failure==null)failure=error;}
        finally {try{if(ready&&!closed&&failure==null)synchronized(actionLock){neutral();}}catch(Exception error){if(!closed&&failure==null)failure=error;}}
    }
    @Override public void stop() throws Exception {stopGeneration++;steerPan=steerTilt=0;if(ready&&!closed){neutral();stopTracking(null);}}
    @Override public void close() throws Exception {
        if(closed)return;Exception error=null;
        try {
            stopGeneration++;
            if(ownsRecording)try {
                if(failure!=null)throw failure;
                long deadline=now()+5000;
                while(true) {
                    Map<String,Object> current=status();
                    if(!(boolean)current.get("transitioning")&&!(boolean)current.get("storing"))break;
                    if(now()>deadline)throw new IllegalStateException("Pocket is still changing recording state; stop it on the camera");
                    Thread.sleep(25);
                }
                recording(false);
            }catch(Exception recordingError){throw new IllegalStateException("Could not confirm that microSD recording stopped; stop it on the Pocket: "+recordingError.getMessage(),recordingError);}
            steerPan=steerTilt=0;
            if(ready&&failure==null)neutral();
        } catch(Exception failure){error=failure;}
        finally {
            if(ownsTracking)try{stopTracking(null);}catch(Exception cleanup){
                String warning="Could not confirm that native tracking stopped; stop it on the Pocket: "+cleanup.getMessage();
                if(error==null)error=new IllegalStateException(warning,cleanup);
                else {error=new IllegalStateException(error.getMessage()+"; "+warning,error);error.addSuppressed(cleanup);}
            }
            closed=true;
            try{if(worker!=null)worker.join(2000);}
            catch(InterruptedException interrupted){if(error==null)error=interrupted;else error.addSuppressed(interrupted);}
            finally {
                if(udp!=null)udp.close();
                try{if(tcp!=null)tcp.close();}
                catch(Exception failure){if(error==null)error=failure;else error.addSuppressed(failure);}
                finally {try{decoder.close();}catch(Exception failure){if(error==null)error=failure;else error.addSuppressed(failure);}}
            }
        }
        if(error!=null)throw error;
    }
}
