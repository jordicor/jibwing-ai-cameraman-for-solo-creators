package com.acerting.jibwing;

import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.content.Context;
import android.os.SystemClock;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Explicit, single-attempt Pocket pairing. Credentials are never persisted or logged. */
@SuppressLint("MissingPermission")
final class PocketBluetooth implements AutoCloseable {
    private static final UUID CONTROL=UUID.fromString("0000fff4-0000-1000-8000-00805f9b34fb"),
        DATA=UUID.fromString("0000fff5-0000-1000-8000-00805f9b34fb"),CCCD=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private final Context context;private final Consumer<String> log;
    private final Object writeLock=new Object();
    private final Map<UUID,Protocol.Reader> readers=new HashMap<>();
    private final ArrayBlockingQueue<String> operations=new ArrayBlockingQueue<>(8);
    private final ScheduledExecutorService writer=Executors.newSingleThreadScheduledExecutor();
    private BluetoothGatt gatt;private BluetoothGattCharacteristic control,data;
    private volatile boolean paired,closing;
    private volatile String ssid="",password="";
    private volatile Exception failure;
    private long nextWrite;

    PocketBluetooth(Context context,Consumer<String> log){this.context=context;this.log=log;}
    String ssid(){return ssid;}String password(){return password;}
    void check(){if(failure!=null)throw new IllegalStateException("Pocket Bluetooth failed: "+failure.getMessage(),failure);}
    private void complete(String operation,int status) {
        if(status!=BluetoothGatt.GATT_SUCCESS)failure=new IllegalStateException("Bluetooth "+operation+" failed ("+status+")");
        if(!operations.offer(operation))failure=new IllegalStateException("Unexpected Bluetooth operation backlog");
    }
    private void await(String expected) throws Exception {
        check();String actual=operations.poll(6,TimeUnit.SECONDS);check();
        if(!expected.equals(actual))throw new IllegalStateException("Bluetooth did not finish "+expected);
    }
    private final BluetoothGattCallback callback=new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g,int status,int state) {
            if(state==BluetoothProfile.STATE_CONNECTED)complete("connect",status);
            else if(state==BluetoothProfile.STATE_DISCONNECTED&&!closing)failure=new IllegalStateException("Pocket Bluetooth disconnected ("+status+")");
        }
        @Override public void onMtuChanged(BluetoothGatt g,int mtu,int status) {
            if(mtu<64)failure=new IllegalStateException("Pocket Bluetooth MTU is too small");complete("mtu",status);
        }
        @Override public void onServicesDiscovered(BluetoothGatt g,int status){complete("services",status);}
        @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int status){complete("descriptor",status);}
        @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int status){complete("write",status);}
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value) {
            try {
                Protocol.Reader reader;
                synchronized(readers){reader=readers.computeIfAbsent(c.getUuid(),key->new Protocol.Reader());}
                for(Protocol.Message message:reader.feed(value))notification(message);
            } catch(Exception error){failure=error;}
        }
    };
    void open(String address) throws Exception {
        BluetoothAdapter adapter=context.getSystemService(BluetoothManager.class).getAdapter();
        if(adapter==null||!adapter.isEnabled())throw new IllegalStateException(context.getString(R.string.bluetooth_off_connect));
        if(!BluetoothAdapter.checkBluetoothAddress(address))throw new IllegalArgumentException(context.getString(R.string.pocket_address_invalid));
        try {
            gatt=adapter.getRemoteDevice(address).connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE);
            if(gatt==null)throw new IllegalStateException("Could not open Bluetooth GATT");
            await("connect");
            if(!gatt.requestMtu(185))throw new IllegalStateException("Could not request a Bluetooth MTU");await("mtu");
            if(!gatt.discoverServices())throw new IllegalStateException("Could not discover Pocket services");await("services");
            for(BluetoothGattService service:gatt.getServices()) {
                if(service.getCharacteristic(CONTROL)!=null)control=service.getCharacteristic(CONTROL);
                if(service.getCharacteristic(DATA)!=null)data=service.getCharacteristic(DATA);
            }
            if(control==null||data==null)throw new IllegalStateException("Device does not expose the Pocket control service");
            for(BluetoothGattCharacteristic characteristic:new BluetoothGattCharacteristic[]{control,data}) {
                if(!gatt.setCharacteristicNotification(characteristic,true))throw new IllegalStateException("Could not enable Bluetooth notifications");
                synchronized(writeLock) {
                    BluetoothGattDescriptor descriptor=characteristic.getDescriptor(CCCD);
                    if(descriptor==null||gatt.writeDescriptor(descriptor,BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)!=BluetoothStatusCodes.SUCCESS)
                        throw new IllegalStateException("Could not subscribe to Pocket notifications");
                    await("descriptor");
                }
            }
            write(control,new byte[]{1,0},BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            send(0,0x2b,new byte[]{4,0},0xf0,0x802b);Thread.sleep(120);
            send(7,0x45,Protocol.PAIR,7,0x8092);waitFor(()->paired,25000,context.getString(R.string.accept_osmo_timeout));
            send(0x53,0x10,new byte[4],0x1c,0x8053);
            writer.scheduleWithFixedDelay(()->{try{send(0,0x2b,new byte[]{1,1},0xf0,0x802b);}catch(Exception error){failure=error;}},0,1,TimeUnit.SECONDS);
            Thread.sleep(800);send(7,7,new byte[0],7,0x8007);
            waitFor(()->!ssid.isEmpty(),5000,"Pocket Wi-Fi network name did not arrive");
            Thread.sleep(500);send(7,0x0e,new byte[0],7,0x800e);
            waitFor(()->!password.isEmpty(),5000,"Pocket Wi-Fi password response did not arrive");
            log.accept(context.getString(R.string.pocket_paired));
        } catch(Exception error){close();throw error;}
    }
    private void write(BluetoothGattCharacteristic characteristic,byte[] bytes,int type) throws Exception {
        synchronized(writeLock) {
            // Pace requests and replies together; the camera can drop adjacent GATT writes.
            long delay=nextWrite-SystemClock.elapsedRealtime();if(delay>0)Thread.sleep(delay);
            check();if(closing)throw new IllegalStateException("Bluetooth is closing");
            if(gatt.writeCharacteristic(characteristic,bytes,type)!=BluetoothStatusCodes.SUCCESS)throw new IllegalStateException("Bluetooth write was refused");
            await("write");
            nextWrite=SystemClock.elapsedRealtime()+120;
        }
    }
    private void send(int set,int id,byte[] payload,int receiver,int sequence) throws Exception {
        write(data,new Protocol.Message(2,receiver,sequence,0x40,set,id,payload).encode(),BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
    }
    private void waitFor(BooleanSupplier ready,long duration,String message) throws Exception {
        long deadline=SystemClock.elapsedRealtime()+duration;
        while(!ready.getAsBoolean()){check();if(SystemClock.elapsedRealtime()>deadline)throw new IllegalStateException(message);Thread.sleep(25);}check();
    }
    private void notification(Protocol.Message message) {
        if((message.flags&0xc0)==0x40)writer.execute(()->{
            try {write(data,message.answer(message.set==0&&message.id==0x81?Protocol.APP_INFO:message.payload,0xc0).encode(),BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);}
            catch(Exception error){failure=error;}
        });
        if(message.set==7&&message.id==0x45&&message.payload.length>=2) {
            int status=message.payload[1]&255;
            if(status==1)paired=true;
            else if(status==2)log.accept(context.getString(R.string.accept_osmo_now));
            else throw new IllegalStateException("Pocket refused pairing ("+status+")");
        } else if(message.set==7&&message.id==0x46) {
            if(message.payload.length==0||message.payload[0]!=1)throw new IllegalStateException("Pocket pairing was declined or timed out");paired=true;
        } else if(message.set==7&&(message.id==7||message.id==0x0e)) {
            byte[] payload=message.payload;
            if(payload.length<2||payload[0]!=0||(payload[1]&255)==0||payload.length<2+(payload[1]&255))throw new IllegalStateException("Invalid camera Wi-Fi credentials");
            String value=new String(payload,2,payload[1]&255,StandardCharsets.UTF_8);
            if(message.id==7)ssid=value;else password=value;
        }
    }
    @Override public void close() {
        closing=true;writer.shutdownNow();
        synchronized(writeLock){if(gatt!=null){gatt.disconnect();gatt.close();gatt=null;}}
        ssid=password="";
    }
}
