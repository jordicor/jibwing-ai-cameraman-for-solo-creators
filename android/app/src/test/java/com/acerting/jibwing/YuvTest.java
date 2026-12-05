package com.acerting.jibwing;

import java.nio.ByteBuffer;
import org.junit.Test;
import static org.junit.Assert.*;

public class YuvTest {
    @Test public void planarPixelsBecomeNv21InVuOrder() {
        ByteBuffer[] planes={ByteBuffer.wrap(new byte[]{1,2,3,4,5,6,7,8}),
            ByteBuffer.wrap(new byte[]{11,12}),ByteBuffer.wrap(new byte[]{21,22})};
        assertArrayEquals(new byte[]{1,2,3,4,5,6,7,8,21,11,22,12},
            Yuv.nv21(planes,new int[]{4,2,2},new int[]{1,1,1},0,0,4,2));
    }

    @Test public void croppedDirectPlanesRespectPaddingPixelStrideAndBufferPosition() {
        ByteBuffer[] planes={ByteBuffer.allocateDirect(73),ByteBuffer.allocateDirect(39),ByteBuffer.allocateDirect(39)};
        for(int y=0;y<6;y++)for(int x=0;x<8;x++)planes[0].put(1+y*12+x,(byte)(y*10+x));
        for(int plane=1;plane<3;plane++)for(int y=0;y<3;y++)for(int x=0;x<4;x++)
            planes[plane].put(3+y*12+x*2,(byte)((plane==1?100:150)+y*10+x));
        planes[0].position(1);planes[1].position(3);planes[2].position(3);
        assertArrayEquals(new byte[]{22,23,24,25,32,33,34,35,(byte)161,111,(byte)162,112},
            Yuv.nv21(planes,new int[]{12,12,12},new int[]{1,2,2},2,2,4,2));
        assertEquals(1,planes[0].position());assertEquals(3,planes[1].position());assertEquals(3,planes[2].position());
    }

    @Test public void theLastRowDoesNotNeedTrailingPadding() {
        ByteBuffer[] planes={ByteBuffer.wrap(new byte[]{1,2,3,4,99,99,5,6,7,8}),
            ByteBuffer.wrap(new byte[]{11,99,12}),ByteBuffer.wrap(new byte[]{21,99,22})};
        assertArrayEquals(new byte[]{1,2,3,4,5,6,7,8,21,11,22,12},
            Yuv.nv21(planes,new int[]{6,4,4},new int[]{1,2,2},0,0,4,2));
    }

    @Test public void incompletePlanesAndUnalignedCropsFail() {
        ByteBuffer[] planes={ByteBuffer.allocate(7),ByteBuffer.allocate(2),ByteBuffer.allocate(2)};
        assertThrows(IllegalArgumentException.class,()->Yuv.nv21(planes,new int[]{4,2,2},new int[]{1,1,1},0,0,4,2));
        assertThrows(IllegalArgumentException.class,()->Yuv.nv21(planes,new int[]{4,2,2},new int[]{1,1,1},1,0,4,2));
    }

    @Test public void aCropCannotReadAcrossTheNextRow() {
        ByteBuffer[] planes={ByteBuffer.allocate(16),ByteBuffer.allocate(4),ByteBuffer.allocate(4)};
        assertThrows(IllegalArgumentException.class,()->Yuv.nv21(planes,new int[]{4,2,2},new int[]{1,1,1},2,0,4,2));
    }
}
