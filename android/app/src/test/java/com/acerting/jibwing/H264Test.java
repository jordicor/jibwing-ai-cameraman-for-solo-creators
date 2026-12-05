package com.acerting.jibwing;

import java.io.ByteArrayOutputStream;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class H264Test {
    @Test public void pictureNalsKeepParametersAndSlicesWithoutAuxiliaryTiming() throws Exception {
        byte[] privateSei=new byte[29];privateSei[0]=6;privateSei[1]=(byte)240;privateSei[2]=25;privateSei[28]=(byte)128;
        // An unescaped prefix in private metadata must not create a fictitious slice.
        privateSei[10]=0;privateSei[11]=0;privateSei[12]=1;privateSei[13]=0x41;
        ByteArrayOutputStream stream=new ByteArrayOutputStream();
        stream.write(Protocol.hex("0000010910"));
        stream.write(H264.annex(privateSei));
        stream.write(Protocol.hex("000000016764001f00000168ee06f2c0000000010601800000016588"));
        List<byte[]> nals=H264.pictureNals(stream.toByteArray());
        assertEquals(3,nals.size());
        assertArrayEquals(Protocol.hex("6764001f"),nals.get(0));
        assertArrayEquals(Protocol.hex("68ee06f2c0"),nals.get(1));
        assertArrayEquals(Protocol.hex("6588"),nals.get(2));
        assertTrue(H264.pictureNals(Protocol.hex("000001091000000001060180")).isEmpty());
    }
    @Test public void truncatedPrivateMetadataIsRejected() {
        assertThrows(IllegalArgumentException.class,()->H264.pictureNals(Protocol.hex("0000000106f01900000141")));
    }
}
