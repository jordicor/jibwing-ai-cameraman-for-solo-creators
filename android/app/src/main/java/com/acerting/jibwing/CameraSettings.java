package com.acerting.jibwing;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pocket 3 status layouts from the MIT protocol references. Unknown values stay unknown. */
final class CameraSettings {
    static final String[] TOPICS={"cam_video_param_v2","cam_image_effect","cam_expo_param","cam_lens_state","cam_sensor_aspect_ratio"};
    static final Map<Integer,String> COLORS=Map.of(0,"normal",0x3c,"hlg",0x3d,"d_log_m");
    static final Map<Integer,String> EXPOSURE_MODES=Map.of(1,"auto",4,"manual");
    static final Map<Integer,Integer> FPS=Map.of(1,24,2,25,3,30,4,48,5,50,6,60,7,120,8,240,0x0a,100);
    static final Map<Integer,String> RESOLUTIONS=Map.of(0x0a,"1920x1080",0x2d,"2688x1512",0x10,"3840x2160",
        0x69,"1080x1080",0x6a,"2160x2160",0x6b,"3072x3072",0x42,"1080x1920",0x43,"1512x2688",0x6c,"1728x3072");
    static final Map<Integer,String> ISO=Map.of(0,"auto",2,"50",3,"100",4,"200",5,"400",6,"800",7,"1600",8,"3200",9,"6400");
    static final java.util.Set<Integer> SHUTTERS=java.util.Set.of(25,30,40,50,60,80,100,120,160,200,240,320,400,500,640,800,
        1000,1250,1600,2000,2500,3200,4000,5000,6400,8000);
    static final class Command {
        final int id;final byte[] payload;
        Command(int id,byte[] payload){this.id=id;this.payload=payload;}
    }
    static Command command(String name,String value) {
        if(name==null||value==null)throw new IllegalArgumentException("Camera setting and value must be strings");
        if(name.equals("color_profile"))for(Map.Entry<Integer,String> entry:COLORS.entrySet())
            if(entry.getValue().equals(value))return new Command(0x42,new byte[]{entry.getKey().byteValue()});
        if(name.equals("exposure_mode"))for(Map.Entry<Integer,String> entry:EXPOSURE_MODES.entrySet())
            if(entry.getValue().equals(value))return new Command(0x1e,new byte[]{entry.getKey().byteValue(),0});
        if(name.equals("white_balance")) {
            if(value.equals("auto"))return new Command(0x2c,new byte[5]);
            for(int kelvin=2000;kelvin<=10000;kelvin+=100)if(value.equals(Integer.toString(kelvin)))
                return new Command(0x2c,new byte[]{6,(byte)(kelvin/100),0,0,0});
        }
        if(name.equals("iso"))for(Map.Entry<Integer,String> entry:ISO.entrySet())
            if(entry.getValue().equals(value))return new Command(0x2a,new byte[]{entry.getKey().byteValue()});
        if(name.equals("shutter"))for(int denominator:SHUTTERS)if(value.equals("1/"+denominator))
            return new Command(0x28,Protocol.buffer(7).put((byte)1).putShort((short)(0x8000|denominator)).put(new byte[]{0,0,0,0x40}).array());
        if(name.equals("ev_thirds"))for(int thirds=-9;thirds<=9;thirds++)if(value.equals(Integer.toString(thirds)))
            return new Command(0x2e,new byte[]{(byte)(0x10+thirds)});
        throw new IllegalArgumentException("Unsupported camera setting/value; use the documented color, WB, exposure, ISO, shutter or EV choices");
    }
    static void requireWritable(Map<String,Object> current,String name,String value) {
        if(((Number)current.get("capture_mode")).intValue()!=1||Boolean.TRUE.equals(current.get("recording"))
            ||Boolean.TRUE.equals(current.get("storing"))||Boolean.TRUE.equals(current.get("transitioning")))
            throw new IllegalStateException("Change recording settings only in normal Video mode while stopped and finished saving");
        if((name.equals("iso")||name.equals("shutter"))&&!"manual".equals(current.get("exposure_mode")))
            throw new IllegalStateException("Select manual exposure explicitly before changing ISO or shutter");
        if(name.equals("ev_thirds")&&!"auto".equals(current.get("exposure_mode")))
            throw new IllegalStateException("Exposure compensation requires auto exposure; select it explicitly first");
        if(name.equals("shutter")) {
            Object fps=((Map<?,?>)current.get("video_format")).get("fps");
            if(!(fps instanceof Number)||!java.util.Set.of(24,25,30,48,50,60).contains(((Number)fps).intValue())
                ||Integer.parseInt(value.substring(2))<((Number)fps).intValue())
                throw new IllegalStateException("Choose a supported video frame rate and a shutter denominator at least as large as its FPS");
        }
    }
    static String selected(Map<String,Object> current,String name) {
        if(name.equals("white_balance")) {
            Map<?,?> wb=(Map<?,?>)current.get("white_balance");
            return "auto".equals(wb.get("mode"))?"auto":"manual".equals(wb.get("mode"))?String.valueOf(wb.get("kelvin")):null;
        }
        Object value=current.get(name.equals("iso")||name.equals("shutter")?"selected_"+name:name);
        return value==null?null:value.toString();
    }
    static boolean confirmed(Map<String,Object> current,String name,String value) {
        try{requireWritable(current,name,value);}catch(IllegalStateException invalid){return false;}
        return value.equals(selected(current,name));
    }
    static Map<String,Object> selections(byte[] iso,byte[] shutter) {
        if(iso.length<2||iso[0]!=0)throw new IllegalStateException("Pocket returned an incomplete ISO selection");
        String selectedShutter=null;
        if(shutter!=null) {
            if(shutter.length<5||shutter[0]!=0)throw new IllegalStateException("Pocket returned an incomplete shutter selection");
            int raw=Protocol.u16(shutter,2);
            if(shutter[1]==1&&shutter[4]==0&&(raw&0x8000)!=0&&(raw&0x7fff)!=0)selectedShutter="1/"+(raw&0x7fff);
        }
        Map<String,Object> result=new LinkedHashMap<>();result.put("selected_iso",ISO.get(iso[1]&255));result.put("selected_shutter",selectedShutter);return result;
    }
    static Map<String,Object> decode(Map<String,CameraProperties.Report> values) {
        int[] lengths={9,6,22,16,1};byte[][] data=new byte[TOPICS.length][];
        for(int i=0;i<TOPICS.length;i++) {
            CameraProperties.Report report=values.get(TOPICS[i]);
            if(report==null||report.data.length<lengths[i])throw new IllegalStateException("Pocket returned incomplete recording settings");
            data[i]=report.data;
        }
        byte[] video=data[0],image=data[1],exposure=data[2],lens=data[3],aspect=data[4];
        String wb=Map.of(0,"auto",6,"manual").get(image[4]&255);
        Integer kelvin="manual".equals(wb)?(image[5]&255)*100:null;
        if(kelvin!=null&&(kelvin<2000||kelvin>10000))throw new IllegalStateException("Pocket reported an invalid manual white balance");
        int shutterCode=Protocol.u16(exposure,20),denominator=shutterCode&0x7fff;
        Double seconds=denominator==0?null:(shutterCode&0x8000)!=0?1.0/denominator:(double)denominator;
        String shutter=denominator==0?null:(shutterCode&0x8000)!=0?"1/"+denominator:denominator+"s";
        Map<String,Object> result=new LinkedHashMap<>(),balance=new LinkedHashMap<>(),format=new LinkedHashMap<>();
        balance.put("mode",wb);balance.put("kelvin",kelvin);
        result.put("color_profile",COLORS.get(image[2]&255));result.put("white_balance",balance);
        result.put("exposure_mode",EXPOSURE_MODES.get(exposure[7]&255));
        long iso=Protocol.u32(exposure,16);result.put("iso",iso==0?null:iso);
        result.put("shutter",shutter);result.put("shutter_seconds",seconds);
        int ev=exposure[6]&255,meter=exposure[15]&255;
        result.put("ev_thirds",ev>=7&&ev<=0x19?ev-0x10:null);
        result.put("meter_thirds",meter>0&&meter<0x20?meter-0x10:null);
        result.put("focus_mode",Map.of(0xb1,"single",0xb2,"continuous").get(lens[0]&255));
        result.put("orientation",Map.of(0,"landscape",1,"portrait").get(aspect[0]&255));
        format.put("resolution",RESOLUTIONS.get(video[0]&255));format.put("fps",FPS.get(video[1]&255));
        format.put("compression",Map.of(0,"h264",1,"hevc").get(video[8]&255));result.put("video_format",format);
        result.put("raw_codes",Map.of("color",image[2]&255,"white_balance",image[4]&255,"exposure",exposure[7]&255,
            "focus",lens[0]&255,"orientation",aspect[0]&255,"resolution",video[0]&255,"fps",video[1]&255,
            "compression",video[8]&255,"shutter",shutterCode));
        result.put("measurement_note","ISO and shutter are current telemetry; the meter is camera-relative, not calibrated scene luminance.");
        return result;
    }
}
