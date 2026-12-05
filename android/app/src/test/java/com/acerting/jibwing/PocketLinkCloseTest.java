package com.acerting.jibwing;

import java.lang.reflect.Field;
import java.net.DatagramSocket;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import org.junit.Test;
import static org.junit.Assert.*;

public class PocketLinkCloseTest {
    private static Field field(Object owner,String name) throws Exception {
        Field result=owner.getClass().getDeclaredField(name);result.setAccessible(true);return result;
    }

    @Test public void interruptedStartupCleanupStillClosesSocketsAndVideoDecoder() throws Exception {
        PocketLink camera=new PocketLink();
        PreviewDecoder decoder=(PreviewDecoder)field(camera,"decoder").get(camera);
        CountDownLatch release=new CountDownLatch(1);
        Thread network=new Thread(()->{try{release.await();}catch(InterruptedException ignored){Thread.currentThread().interrupt();}});
        // Unbound sockets never contact the LAN. Interrupt the join of an in-progress opener.
        DatagramSocket udp=new DatagramSocket(null);Socket tcp=new Socket();
        field(camera,"worker").set(camera,network);field(camera,"udp").set(camera,udp);field(camera,"tcp").set(camera,tcp);
        network.start();
        try {
            Thread.currentThread().interrupt();
            assertThrows(InterruptedException.class,camera::close);
            assertTrue(udp.isClosed());assertTrue(tcp.isClosed());
            assertFalse(((Thread)field(decoder,"worker").get(decoder)).isAlive());
        } finally {
            Thread.interrupted();release.countDown();network.join(2000);
            udp.close();tcp.close();decoder.close();
        }
    }
}
