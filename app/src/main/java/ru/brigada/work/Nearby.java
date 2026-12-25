package ru.brigada.work;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.os.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

// A temporary foreground-only channel, independent of the regular brigade radio.
final class Nearby {
    final Transfer ui;
    final long prefix=0x564f524b4a4f494eL;
    final AtomicBoolean connecting=new AtomicBoolean();
    BluetoothLeScanner scanner;
    BluetoothLeAdvertiser ad;
    volatile BluetoothServerSocket server;
    volatile BluetoothSocket socket;
    volatile boolean stopped;
    Nearby(Transfer ui){this.ui=ui;}
    void start(boolean boss)throws Exception{
        BluetoothAdapter bt=ui.getSystemService(BluetoothManager.class).getAdapter();
        if(boss){
            server=bt.listenUsingInsecureL2capChannel();
            ad=bt.getBluetoothLeAdvertiser();
            ParcelUuid tag=new ParcelUuid(new UUID(prefix,(Wire.rng.nextLong()&~65535L)|server.getPsm()));
            ad.startAdvertising(new AdvertiseSettings.Builder().setConnectable(true)
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY).build(),
                new AdvertiseData.Builder().addServiceUuid(tag).build(),advertising);
            new Thread(()->{
                try{socket=server.accept();stopSearch();exchange();}
                catch(Exception e){fail();}
            }).start();
        }else{
            scanner=bt.getBluetoothLeScanner();
            ScanFilter filter=new ScanFilter.Builder().setServiceUuid(new ParcelUuid(new UUID(prefix,0)),
                new ParcelUuid(new UUID(-1L,0))).build();
            scanner.startScan(Collections.singletonList(filter),new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),scanning);
        }
    }
    void exchange()throws Exception{
        if(stopped){socket.close();return;}
        ui.exchange(socket.getInputStream(),socket.getOutputStream());
    }
    void fail(){if(!stopped)ui.fail(Lang.t("Связь прервана. Снова откройте подключение на обоих телефонах."));}
    final AdvertiseCallback advertising=new AdvertiseCallback(){
        public void onStartFailure(int code){fail();}
    };
    final ScanCallback scanning=new ScanCallback(){
        public void onScanFailed(int code){fail();}
        public void onScanResult(int type,ScanResult result){
            if(stopped||result.getScanRecord()==null)return;
            List<ParcelUuid> ids=result.getScanRecord().getServiceUuids();
            if(ids==null)return;
            for(ParcelUuid id:ids){
                UUID u=id.getUuid();
                if(u.getMostSignificantBits()!=prefix||!connecting.compareAndSet(false,true))continue;
                stopSearch();
                new Thread(()->{
                    try{
                        socket=result.getDevice().createInsecureL2capChannel((int)(u.getLeastSignificantBits()&65535));
                        if(stopped){socket.close();return;}
                        socket.connect();exchange();
                    }catch(Exception e){fail();}
                }).start();break;
            }
        }
    };
    void stopSearch(){
        try{if(ad!=null)ad.stopAdvertising(advertising);}catch(Exception ignored){}
        try{if(scanner!=null)scanner.stopScan(scanning);}catch(Exception ignored){}
        try{if(server!=null)server.close();}catch(Exception ignored){}
    }
    void close(){
        stopped=true;stopSearch();
        try{if(socket!=null)socket.close();}catch(Exception ignored){}
    }
}
