package ru.brigada.work;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import static ru.brigada.work.Wire.*;

public final class Duty extends Service {
    static volatile Duty instance;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable poll=this::update;
    private Radio radio;
    private String previous="";
    private long retryAt;
    private int prevType=-1,prevCount=-1;
    private boolean joined;
    static boolean refresh(){
        Duty d=instance;
        if(d==null)return false;
        d.h.post(d.poll);return true;
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){
        super.onCreate();
        NotificationChannel channel=new NotificationChannel("duty6",Lang.t("Смена и обмен"),NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);channel.setSound(null,null);channel.enableVibration(false);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
        NotificationChannel counted=new NotificationChannel("active10",Lang.t("Активные работы"),NotificationManager.IMPORTANCE_LOW);
        counted.setShowBadge(true);counted.setSound(null,null);counted.enableVibration(false);
        getSystemService(NotificationManager.class).createNotificationChannel(counted);
    }
    private void display(String text,boolean ble){
        int type=Build.VERSION.SDK_INT>=34?ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE:0;
        if(ble)type|=ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
        String label=Hours.local.status();
        int count=joined?CountWidget.active():0;
        if(count>0&&Shift.night(Shift.now()))label=Lang.t("Ночная работа");
        if(type==prevType&&count==prevCount&&(label+text).equals(previous))return;
        if(count!=prevCount)CountWidget.update(this,count);
        Notification n=new Notification.Builder(this,count>0?"active10":"duty6").setNumber(count)
            .setSmallIcon(getApplicationInfo().icon)
            .setContentTitle(Lang.t("Тригада · ")+label)
            .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(Reminders.show(this)).build();
        int id=count>0?10:6;
        if(type!=prevType||(prevCount>0)!=(count>0))startForeground(id,n,type);
        else getSystemService(NotificationManager.class).notify(id,n);
        prevCount=count;
        prevType=type;previous=label+text;
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(!Accounts.prefs(this).contains("token")||!Roster.working(this)){stopSelf();return START_NOT_STICKY;}
        if(instance!=this){
            display(Lang.t("Проверка расписания"),false);instance=this;
            Exchange.alarm(this,3,0);
        }
        update();return START_STICKY;
    }
    private String summary(){
        synchronized(Store.class){
            if(!joined)return Lang.t("Журнал недоступен");
            Wire.Person p=Shared.involved(Store.book,Store.id);
            int active=0,paused=0,planned=0;long t=System.currentTimeMillis();
            for(Job j:p.jobs)if(j.end==0){if(j.begin>t)planned++;else if(j.paused(t))paused++;else active++;}
            return active+paused+planned==0?Lang.t("Свободен"):Lang.t("В работе ")+active+Lang.t(" · Пауза ")+paused+(planned==0?"":Lang.t(" · Запланировано ")+planned);
        }
    }
    private void closeRadio(){
        if(radio!=null)radio.shutdown();
        radio=null;
    }
    private void update(){
        if(instance!=this)return;
        h.removeCallbacks(poll);
        if(!Roster.working(this)){closeRadio();Exchange.schedule(this);stopSelf();return;}
        boolean due=false;
        try{
            if(!joined){Store.init(this);joined=true;}
            try{Idle.evaluate(this);}catch(Exception ignored){}
            due=Exchange.due(this);
            if(due)DriveSync.auto(this);
            boolean allowed=Exchange.allowed(this);
            boolean bluetooth=due&&allowed&&Exchange.bluetooth(this);
            if(!bluetooth){
                closeRadio();retryAt=0;
                Store.status=!due?(Lang.english?"Sync from ":"Обмен с ")+Hours.fmt(Hours.local.start):!allowed?Lang.t("Нет доступа к Bluetooth"):Lang.t("Включите Bluetooth");
            }else{
                long now=SystemClock.elapsedRealtime();
                if(radio!=null&&radio.dead){radio=null;retryAt=now+30000;}
                if(radio==null&&now>=retryAt){
                    display(summary()+Lang.t(" · Запуск Bluetooth"),true);
                    radio=new Radio(this);radio.start();
                }
            }
            display(summary()+" · "+Store.status,Radio.running&&allowed);
        }catch(Exception e){
            closeRadio();Store.status=Lang.t("Повторная попытка через минуту");
            display(summary()+" · "+Store.status,false);
        }
        long delay=due?15000L:60000L;
        if(Idle.scheduled>0)delay=Math.min(delay,Math.max(250L,Idle.scheduled-System.currentTimeMillis()));
        if(Idle.due!=0)delay=Math.min(delay,Math.max(500L,Idle.due-System.currentTimeMillis()));
        h.postDelayed(poll,delay);
    }
    @Override public void onDestroy(){
        instance=null;CountWidget.update(this,0);h.removeCallbacksAndMessages(null);closeRadio();super.onDestroy();
    }
}
