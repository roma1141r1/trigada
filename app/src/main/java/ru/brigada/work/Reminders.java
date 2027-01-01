package ru.brigada.work;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.*;
import java.time.*;
import java.util.Locale;

public class Reminders extends BroadcastReceiver {
    static final String FIRE="ru.brigada.work.REMINDER";
    static final int FLAGS=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
    static final String QUIET="shift5",BELL="shift1";
    static boolean enabled(Context c){return Accounts.prefs(c).getBoolean("alerts",true);}
    static boolean precise(Context c){return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static boolean allowed(Context c){return c.getSystemService(NotificationManager.class).areNotificationsEnabled();}
    static PendingIntent show(Context c){
        return PendingIntent.getActivity(c,80,new Intent(c,Gate.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),FLAGS);
    }
    static void channels(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel quiet=new NotificationChannel(QUIET,Lang.t("За 5 минут · вибрация"),NotificationManager.IMPORTANCE_DEFAULT);
        quiet.setShowBadge(false);quiet.setSound(null,null);quiet.enableVibration(true);quiet.setVibrationPattern(new long[]{0,150});
        nm.createNotificationChannel(quiet);
        NotificationChannel bell=new NotificationChannel(BELL,Lang.t("За 1 минуту · звонок"),NotificationManager.IMPORTANCE_HIGH);
        bell.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        bell.setShowBadge(false);bell.enableVibration(false);nm.createNotificationChannel(bell);
    }
    static void cancelAll(Context c){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        for(int i=0;i<Shift.events.length;i++){
            for(int lead:new int[]{1,5}){
                Intent it=new Intent(c,Reminders.class).setAction(FIRE);
                am.cancel(PendingIntent.getBroadcast(c,i*10+lead,it,FLAGS));
            }
            c.getSystemService(NotificationManager.class).cancel(100+i);
        }
    }
    static void schedule(Context c){
        if(!Accounts.prefs(c).contains("token"))return;
        if(!Roster.working(c)){cancelAll(c);return;}
        channels(c);
        for(int i=0;i<Shift.events.length;i++){arm(c,i,5);arm(c,i,1);}
    }
    static void arm(Context c,int i,int lead){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        long t=Roster.get(c).next(System.currentTimeMillis(),i,lead,ZoneId.systemDefault());
        Intent it=new Intent(c,Reminders.class).setAction(FIRE).putExtra("event",i).putExtra("lead",lead).putExtra("when",t);
        PendingIntent pi=PendingIntent.getBroadcast(c,i*10+lead,it,FLAGS);
        if((i>0&&i<7&&(Shift.events[i]<=Hours.local.start||Shift.events[i]>=Hours.local.end))||!enabled(c)||!allowed(c)){am.cancel(pi);return;}
        if(precise(c))try{
            if(lead==1)am.setAlarmClock(new AlarmManager.AlarmClockInfo(t,show(c)),pi);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t,pi);
            return;
        }catch(SecurityException ignored){}
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t,pi);
    }
    public void onReceive(Context c,Intent intent){
        if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))Updates.clean(c);
        if(!FIRE.equals(intent.getAction())){Exchange.schedule(c);schedule(c);return;}
        int i=intent.getIntExtra("event",-1),lead=intent.getIntExtra("lead",0);
        if(i<0||i>=Shift.events.length||(lead!=5&&lead!=1))return;
        long due=intent.getLongExtra("when",0),now=System.currentTimeMillis();
        if(!Roster.working(c)){Roster.schedule(c);return;}
        arm(c,i,lead);
        if(!Roster.working(c)||!enabled(c)||!allowed(c)||now<due||now-due>=60000L)return;
        int minute=Hours.local.event(i);
        String time=String.format(Locale.ROOT,"%02d:%02d",minute/60,minute%60);
        Notification n=new Notification.Builder(c,lead==1?BELL:QUIET)
            .setSmallIcon(c.getApplicationInfo().icon).setContentTitle(Lang.t(Shift.names[i])+Lang.t(" в ")+time)
            .setContentText(lead==1?Lang.t("Через 1 минуту"):Lang.t("Через 5 минут"))
            .setCategory(Notification.CATEGORY_ALARM).setContentIntent(show(c))
            .setAutoCancel(true).setTimeoutAfter(lead==1?10000L:235000L).build();
        try{c.getSystemService(NotificationManager.class).notify(100+i,n);}catch(SecurityException ignored){}
    }
}
