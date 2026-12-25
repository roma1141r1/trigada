package ru.brigada.work;
import android.app.*;
import android.os.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import java.util.*;
import java.nio.ByteBuffer;
import java.util.concurrent.*;
import java.io.*;
import static ru.brigada.work.Wire.*;

final class Radio extends ContextWrapper {
    Radio(Context c){super(c);}
    static volatile boolean running;
    volatile boolean dead;
    final Handler h=new Handler(Looper.getMainLooper());
    final ExecutorService workers=Executors.newFixedThreadPool(4);
    final Set<BluetoothSocket> sockets=ConcurrentHashMap.newKeySet();
    final Map<Long,Long> seen=new HashMap<>();
    BluetoothLeScanner scan;
    BluetoothLeAdvertiser ad;
    BluetoothServerSocket server;
    BluetoothAdapter bt;
    String group;
    long prefix,tag;
    boolean busy;
    void fail(String s){
        h.post(()->{if(!dead){Store.status=s;shutdown();}});
    }
    void start(){
        if(!Exchange.due(Radio.this)||!Exchange.allowed(this)){shutdown();return;}
        try{
            group=Store.group;
            if(group.isEmpty()||!Store.enrolled())throw new IOException();
            bt=getSystemService(BluetoothManager.class).getAdapter();
            if(bt==null||!bt.isEnabled()){fail(Lang.t("Включите Bluetooth"));return;}
            ad=bt.getBluetoothLeAdvertiser();scan=bt.getBluetoothLeScanner();
            if(ad==null||scan==null){fail(Lang.t("Недоступна передача BLE"));return;}
            server=bt.listenUsingInsecureL2capChannel();
            prefix=ByteBuffer.wrap(hash("BLE8"+group)).getLong();
            tag=((rng.nextLong()&0xffffffffL)<<16)|(server.getPsm()&65535L);
            ParcelUuid uuid=new ParcelUuid(new UUID(prefix,tag));
            running=true;Store.status=Lang.t("Запуск Bluetooth…");
            ad.startAdvertising(new AdvertiseSettings.Builder().setConnectable(true)
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED).build(),
                new AdvertiseData.Builder().addServiceUuid(uuid).build(),announce);
            ScanFilter filter=new ScanFilter.Builder().setServiceUuid(new ParcelUuid(new UUID(prefix,0)),
                new ParcelUuid(new UUID(-1L,0L))).build();
            scan.startScan(Collections.singletonList(filter),new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_BALANCED).build(),listener);
            workers.execute(()->{
                try{while(!dead){
                    BluetoothSocket s=server.accept();
                    if(dead||!Exchange.due(Radio.this)||sockets.size()>=3){s.close();continue;}
                    sockets.add(s);workers.execute(()->exchange(s,false));
                }}catch(Exception e){fail(Lang.t("Bluetooth прерван • ожидаю повторного запуска"));}
            });
            h.postDelayed(this::watch,10000);

        }catch(Exception e){fail(Lang.t("Ошибка запуска BLE • ")+e.getClass().getSimpleName());return;}
    }
    void watch(){
        if(dead)return;
        if(!Exchange.due(Radio.this)){shutdown();return;}
        try{
            if(!bt.isEnabled()){fail(Lang.t("Bluetooth отключён • ожидаю повторного запуска"));return;}
            Store.heartbeat(group);
        }catch(Exception e){fail(Lang.t("Ошибка доступа к журналу или Bluetooth"));return;}
        h.postDelayed(this::watch,10000);
    }
    final AdvertiseCallback announce=new AdvertiseCallback(){
        public void onStartSuccess(AdvertiseSettings s){if(!dead)Store.status=Lang.t("Идёт поиск коллег");}
        public void onStartFailure(int n){fail(Lang.t("Ошибка публикации BLE ")+n);}
    };
    final ScanCallback listener=new ScanCallback(){
        public void onScanFailed(int n){fail(Lang.t("Ошибка поиска BLE ")+n);}
        public void onScanResult(int type,ScanResult result){
            if(dead||busy||!Exchange.due(Radio.this)||result.getScanRecord()==null)return;
            List<ParcelUuid> ids=result.getScanRecord().getServiceUuids();
            if(ids==null)return;
            for(ParcelUuid u:ids){
                UUID v=u.getUuid();long peer=v.getLeastSignificantBits();
                // One initiator per pair, selected by random session tag.
                if(v.getMostSignificantBits()!=prefix||peer<=tag||peer>0xffffffffffffL)continue;
                long now=SystemClock.elapsedRealtime();
                if(seen.getOrDefault(peer,0L)>now)continue;
                seen.put(peer,now+20000);busy=true;
                workers.execute(()->{
                    try{
                        BluetoothSocket s=result.getDevice().createInsecureL2capChannel((int)(peer&65535));
                        sockets.add(s);exchange(s,true);
                    }catch(Exception e){if(!dead)Store.status=Lang.t("Не удалось подключиться • повторяю");}
                    finally{h.post(()->busy=false);}
                });
                break;
            }
        }
    };
    void close(BluetoothSocket s){try{s.close();}catch(IOException ignored){}}
    void exchange(BluetoothSocket s,boolean client){
        Runnable timeout=()->close(s);
        h.postDelayed(timeout,45000);
        try{
            if(dead||!Exchange.due(Radio.this))return;
            if(client)s.connect();
            Link l=new Link(s.getInputStream(),s.getOutputStream(),group);
            l.localVersion=Updates.local(this);
            Book updates=l.sync(Store.forGroup(group),client);
            if(!dead&&Exchange.due(Radio.this))Store.accept(group,updates);
            if(!dead)Store.status=Lang.t("Идёт поиск коллег");
            if(!dead&&Updates.needed(l)){
                h.removeCallbacks(timeout);h.postDelayed(timeout,180000);
                try{Updates.transfer(this,l);}catch(Exception updateError){/* A completed journal exchange stays valid. */}
            }
        }catch(Exception e){if(!dead)Store.status=Lang.t("Обмен прерван • повторяю");}
        finally{h.removeCallbacks(timeout);sockets.remove(s);close(s);}
    }
    void shutdown(){
        if(dead)return;
        dead=true;running=false;
        h.removeCallbacksAndMessages(null);
        try{if(scan!=null)scan.stopScan(listener);}catch(Exception ignored){}
        try{if(ad!=null)ad.stopAdvertising(announce);}catch(Exception ignored){}
        try{if(server!=null)server.close();}catch(Exception ignored){}
        for(BluetoothSocket s:sockets)close(s);
        workers.shutdownNow();
    }
}
