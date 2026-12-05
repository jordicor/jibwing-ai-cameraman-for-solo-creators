package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;

public class PhoneVisionTest {
    @Test public void phoneGeometryIsNotMirroredAndSupportsAllOrientations() {
        assertEquals(90,PhoneVision.rotation(90,0,false));
        assertEquals(180,PhoneVision.rotation(90,90,false));
        assertEquals(0,PhoneVision.rotation(90,270,false));
        assertEquals(270,PhoneVision.rotation(270,0,true));
        assertEquals(180,PhoneVision.rotation(270,90,true));
        assertEquals(0,PhoneVision.rotation(270,270,true));
    }
    @Test public void actualDeviceZoomRangeIncludesWideAnglesAndRejectsInvalidRequests() {
        assertEquals(.6f,PhoneVision.zoom(.6,.6f,10),.0001);
        for(double value:new double[]{0,.1,11,Double.NaN,Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->PhoneVision.zoom(value,.6f,10));
        PhoneVision.source("phone:0");PhoneVision.source("phone:100");
        for(String value:new String[]{null,"front","pocket","phone:","phone:../0"})
            assertThrows(IllegalArgumentException.class,()->PhoneVision.source(value));
    }
}
