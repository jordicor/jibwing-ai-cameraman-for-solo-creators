package com.acerting.jibwing;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.List;
import java.util.Map;

public class TrackingTest {
    @Test public void observationBoundsFrameAndSubjectReceiptTimes() {
        assertEquals(3,Tracking.observationSkew(1430,1433));
        assertThrows(IllegalStateException.class,()->Tracking.observationSkew(1080,700));
        assertThrows(IllegalStateException.class,()->Tracking.observationSkew(1080,1400));
    }
    @Test public void selfieParameterIsSeparateFromMirroringAndRejectsUnknownReplies() {
        assertArrayEquals(Protocol.hex("00012400"),Tracking.selfieParameter(null));
        assertArrayEquals(Protocol.hex("010124000101"),Tracking.selfieParameter(true));
        assertArrayEquals(Protocol.hex("010124000100"),Tracking.selfieParameter(false));
        assertTrue(Tracking.selfieState(Protocol.hex("00000124000101")));
        assertFalse(Tracking.selfieState(Protocol.hex("00000124000100")));
        assertThrows(IllegalStateException.class,()->Tracking.selfieState(Protocol.hex("00000138000100")));
        assertThrows(IllegalStateException.class,()->Tracking.selfieState(Protocol.hex("00000124000102")));
    }
    @Test public void selectionMatchesTheConfirmedWireFormat() {
        assertArrayEquals(Protocol.hex("01000007000000003f0000003fcdcc4c3ecdcccc3e"),Tracking.selection(7,List.of(.5,.5,.2,.4)));
        assertThrows(IllegalArgumentException.class,()->Tracking.selection(1,List.of(.99,.5,.2,.1)));
        assertThrows(IllegalArgumentException.class,()->Tracking.selection(1,List.of(.5,.5,Double.NaN,.1)));
        assertThrows(IllegalArgumentException.class,()->Tracking.selection(1,List.of(true,.5,.2,.1)));
    }
    @Test public void staleOrLostBoxesAreNotVisibleEvenWhileEnabled() {
        byte[] box=Protocol.hex("0000000000a04181cc003f81b6003fc040533da0a0aa3d");
        Tracking.Subject subject=new Tracking.Subject(box,1000);
        assertEquals(true,Tracking.state(Protocol.hex("00010100"),subject,1100).get("subject_visible"));
        assertEquals(false,Tracking.state(Protocol.hex("00010100"),subject,1800).get("subject_visible"));
        Map<String,Object> idle=Tracking.state(Protocol.hex("00000100"),subject,1100);
        assertEquals(false,idle.get("active"));assertEquals(1,idle.get("target_id"));assertEquals(false,idle.get("subject_visible"));
        box[5]=(byte)0x80;box[6]=0x3f;
        assertEquals(false,Tracking.state(Protocol.hex("00010100"),new Tracking.Subject(box,1000),1100).get("subject_visible"));
    }
    @Test public void aViewExpiresAndCannotBeReusedAfterAMoveOrSelection() {
        Tracking tracking=new Tracking();String id=tracking.issue(1000);tracking.consume(id,1100);
        assertThrows(IllegalArgumentException.class,()->tracking.consume(id,1200));
        String expired=tracking.issue(1000);assertThrows(IllegalArgumentException.class,()->tracking.consume(expired,11001));
        String moved=tracking.issue(1000);tracking.invalidate();assertThrows(IllegalArgumentException.class,()->tracking.consume(moved,1200));
    }
}
