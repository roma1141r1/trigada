package ru.brigada.work;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.io.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import static ru.brigada.work.Wire.*;

final class Updates {
    static final int ID=813;
    static final AtomicBoolean downloading=new AtomicBoolean();
    static volatile String state="";
    static File ready(Context c){return new File(c.getFilesDir(),"upgrade.apk");}
    static PackageInfo current(Context c)throws Exception{
        return c.getPackageManager().getPackageInfo(c.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
    }
    static PackageInfo verify(Context c,File f)throws Exception{
        PackageInfo local=current(c);
        PackageInfo next=c.getPackageManager().getPackageArchiveInfo(f.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
        check(next!=null&&local.packageName.equals(next.packageName)&&next.getLongVersionCode()>local.getLongVersionCode());
        check(next.signingInfo!=null&&local.signingInfo!=null);
        check(Arrays.equals(local.signingInfo.getApkContentsSigners(),next.signingInfo.getApkContentsSigners()));
        return next;
    }
    static void show(Context c,String text,int pct,boolean ready){
        state=text;
        if(!Reminders.allowed(c))return;
        try{
            NotificationManager nm=c.getSystemService(NotificationManager.class);
            NotificationChannel ch=new NotificationChannel("updates13",Lang.t("Обновления"),NotificationManager.IMPORTANCE_DEFAULT);
            ch.setShowBadge(false);nm.createNotificationChannel(ch);
            Notification.Builder b=new Notification.Builder(c,"updates13")
                .setSmallIcon(c.getApplicationInfo().icon).setContentTitle(Lang.t("Тригада · обновление"))
                .setContentText(text).setOnlyAlertOnce(true).setOngoing(!ready&&pct>=0).setAutoCancel(ready);
            if(pct>=0)b.setProgress(100,pct,false);
            if(ready)b.setContentIntent(PendingIntent.getActivity(c,ID,new Intent(c,Install.class),Reminders.FLAGS));
            else if(pct<0)b.setTimeoutAfter(15000);
            nm.notify(ID,b.build());
        }catch(RuntimeException ignored){}
    }
    static long local(Context c)throws Exception{
        long installed=current(c).getLongVersionCode();
        if(Store.me.pub.equals(Store.rootText))return installed;
        long saved=Store.pref.getLong("upgradeVersion",0);
        return -Math.max(installed,ready(c).isFile()?saved:0);
    }
    static boolean needed(Link l){return l.localVersion>0&&l.peerVersion<0&&l.localVersion> -l.peerVersion||
        l.localVersion<0&&l.peerVersion> -l.localVersion;}
    static void transfer(Context c,Link l)throws Exception{
        if(!needed(l)||!Exchange.due(c))return;
        if(l.localVersion>0){
            check(Store.me.pub.equals(Store.rootText)&&Store.pref.contains("admin"));
            Distribution.offer(l,new File(c.getApplicationInfo().sourceDir),l.localVersion,Store.device);
            return;
        }
        if(!downloading.compareAndSet(false,true))return;
        File part=new File(c.getFilesDir(),"upgrade-part.apk");
        try{
            check(l.peerVersion> -local(c));
            long[] lastProgress={0};
            Distribution.receive(l,part,l.peerVersion,Store.root,pct->{
                if(!Exchange.due(c))throw new IllegalStateException();
                long now=SystemClock.elapsedRealtime();
                if(pct==0||now-lastProgress[0]>=500){
                    show(c,Lang.t("Скачивается по Bluetooth · ")+pct+"%",pct,false);
                    lastProgress[0]=now;
                }
            });
            PackageInfo next=verify(c,part);check(next.getLongVersionCode()==l.peerVersion);
            check(part.renameTo(ready(c)));
            Store.pref.edit().putLong("upgradeVersion",l.peerVersion).apply();
            show(c,Lang.t("Версия ")+next.versionName+Lang.t(" скачана. Нажмите для установки"),-1,true);
        }catch(Exception e){
            show(c,Lang.t("Загрузка прервана. Повтор при встрече с администратором"),-1,false);throw e;
        }finally{part.delete();downloading.set(false);}
    }
    static void clean(Context c){
        try{
            File f=ready(c);
            if(f.exists()&&Accounts.prefs(c).getLong("upgradeVersion",0)<=current(c).getLongVersionCode()){
                f.delete();Accounts.prefs(c).edit().remove("upgradeVersion").apply();
                c.getSystemService(NotificationManager.class).cancel(ID);state="";
            }
        }catch(Exception ignored){}
    }
}
