package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.HashMap;
import java.util.Map;

public class CameraSettingsTest {
    @Test public void capturedWriteBytesAreExactAndInvalidValuesFail() {
        assertArrayEquals(new byte[]{1,120,(byte)0x80,0,0,0,0x40},CameraSettings.command("shutter","1/120").payload);
        assertArrayEquals(new byte[]{6,56,0,0,0},CameraSettings.command("white_balance","5600").payload);
        assertArrayEquals(new byte[]{0x3d},CameraSettings.command("color_profile","d_log_m").payload);
        assertEquals(0x2e,CameraSettings.command("ev_thirds","-2").id);
        assertArrayEquals(new byte[]{14},CameraSettings.command("ev_thirds","-2").payload);
        for(String[] invalid:new String[][]{{"iso","77"},{"white_balance","5650"},{"shutter","1/77"},{"ev_thirds","10"}})
            assertThrows(IllegalArgumentException.class,()->CameraSettings.command(invalid[0],invalid[1]));
    }
    @Test public void writesRequireStandbyAndExplicitExposureModeAndValidVideoShutter() {
        Map<String,Object> current=new HashMap<>(CameraSettings.decode(reports()));
        current.putAll(Map.of("capture_mode",1,"recording",false,"transitioning",false,"storing",false));
        CameraSettings.requireWritable(current,"shutter","1/50");
        current.put("video_format",Map.of("fps",60));
        assertThrows(IllegalStateException.class,()->CameraSettings.requireWritable(current,"shutter","1/50"));
        assertThrows(IllegalStateException.class,()->CameraSettings.requireWritable(current,"ev_thirds","0"));
        current.put("exposure_mode","auto");
        assertThrows(IllegalStateException.class,()->CameraSettings.requireWritable(current,"iso","800"));
        current.put("recording",true);
        assertThrows(IllegalStateException.class,()->CameraSettings.requireWritable(current,"white_balance","auto"));
    }
    @Test public void selectedValuesDoNotConfuseAutomaticTelemetryWithManualSelections() {
        Map<String,Object> result=CameraSettings.selections(new byte[]{0,0},null);
        assertEquals("auto",result.get("selected_iso"));assertNull(result.get("selected_shutter"));
        result=CameraSettings.selections(new byte[]{0,6},new byte[]{0,1,120,(byte)0x80,0});
        assertEquals("800",result.get("selected_iso"));assertEquals("1/120",result.get("selected_shutter"));
    }
    @Test public void selectionInAnotherExposureOrCaptureModeIsNotConfirmation() {
        Map<String,Object> current=new HashMap<>(CameraSettings.decode(reports()));
        current.putAll(Map.of("capture_mode",1,"recording",false,"transitioning",false,"storing",false,"selected_iso","auto"));
        assertTrue(CameraSettings.confirmed(current,"iso","auto"));
        current.put("exposure_mode","auto");assertFalse(CameraSettings.confirmed(current,"iso","auto"));
        current.put("capture_mode",5);assertFalse(CameraSettings.confirmed(current,"color_profile","d_log_m"));
    }
    static Map<String,CameraProperties.Report> reports() {
        Map<String,CameraProperties.Report> result=new HashMap<>();
        byte[] exposure=new byte[22];exposure[6]=14;exposure[7]=4;exposure[15]=19;
        exposure[16]=(byte)0x90;exposure[17]=1;exposure[20]=50;exposure[21]=(byte)0x80;
        byte[] lens=new byte[16];lens[0]=(byte)0xb2;lens[14]=(byte)217;
        byte[][] values={new byte[]{0x10,2,0,0,0,0,0,0,1},new byte[]{0,0,0x3d,0,6,56},exposure,lens,new byte[]{0}};
        for(int i=0;i<values.length;i++)result.put(CameraSettings.TOPICS[i],new CameraProperties.Report(CameraSettings.TOPICS[i],values[i],100));
        return result;
    }
    @Test public void readbackSeparatesColorExposureAndEffectiveValues() {
        Map<String,Object> result=CameraSettings.decode(reports());
        assertEquals("d_log_m",result.get("color_profile"));assertEquals("manual",result.get("exposure_mode"));
        assertEquals(400L,result.get("iso"));assertEquals("1/50",result.get("shutter"));assertEquals(.02,(Double)result.get("shutter_seconds"),.00001);
        assertEquals(Map.of("mode","manual","kelvin",5600),result.get("white_balance"));
        assertEquals(Map.of("resolution","3840x2160","fps",25,"compression","hevc"),result.get("video_format"));
    }
    @Test public void unknownEnumsStayUnknownAndMissingPropertiesFail() {
        Map<String,CameraProperties.Report> reports=reports();reports.get("cam_image_effect").data[2]=(byte)255;
        assertNull(CameraSettings.decode(reports).get("color_profile"));reports.remove("cam_expo_param");
        assertThrows(IllegalStateException.class,()->CameraSettings.decode(reports));
    }
}
