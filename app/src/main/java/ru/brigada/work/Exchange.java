package ru.brigada.work;
import android.app.*;
import android.content.*;
import android.bluetooth.*;
import java.time.*;

public class Exchange extends BroadcastReceiver {
    static final String[] permissions={"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_ADVERTISE"};
    static boolean allowed(Context c){
        for(String s:permissions)if(c.checkSelfPermission(s)!=0)return false;
        return true;
    }
    static boolean admin(Context c){return Accounts.prefs(c).contains("admin");}
    static String hours(Context c){
        return admin(c)?Lang.t("Круглосуточно на вахте"):Hours.local.range()+(Lang.english?" and during night work":" и во время ночной работы");
    }
    static boolean due(Context c){
        synchronized(Store.class){
            return Shift.sync(System.currentTimeMillis(),ZoneId.systemDefault(),Roster.get(c),admin(c),
                Store.enrolled()?Shared.involved(Store.book,Store.id):null);
        }
    }
    static boolean bluetooth(Context c){
        try{
            BluetoothAdapter a=c.getSystemService(BluetoothManager.class).getAdapter();
            return a!=null&&a.isEnabled();
        }catch(Exception e){return false;}
    }
    static void alarm(Context c,int code,long time){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        PendingIntent pi=PendingIntent.getBroadcast(c,code,new Intent(c,Exchange.class),Reminders.FLAGS);
        if(time==0){am.cancel(pi);return;}
        if(am.canScheduleExactAlarms())try{
            if(code>=3)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,pi);
            else am.setAlarmClock(new AlarmManager.AlarmClockInfo(time,Reminders.show(c)),pi);
            return;
        }catch(SecurityException ignored){}
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,pi);
    }
    static void retry(Context c){
        if(due(c)&&allowed(c))alarm(c,3,System.currentTimeMillis()+300000L);
    }
    static void schedule(Context c){
        if(!Accounts.prefs(c).contains("token"))return;
        if(!Roster.schedule(c))return;
        Rotation cycle=Roster.get(c);
        long now=System.currentTimeMillis();ZoneId zone=ZoneId.systemDefault();
        alarm(c,1,cycle.next(now,0,0,zone));alarm(c,2,cycle.next(now,Shift.events.length-1,0,zone));
        int brief=Accounts.prefs(c).getInt("briefMinute",-1);
        if(brief>=0){
            LocalDate day=LocalDate.now(zone);
            if(Shift.at(day,brief,zone)<=now)day=day.plusDays(1);
            if(!cycle.working(day))day=cycle.change(day);
            alarm(c,6,Shift.at(day,brief,zone));
        }else alarm(c,6,0);
        if(cycle.working(LocalDate.now()))apply(c);
    }
    static void apply(Context c){
        if(!Accounts.prefs(c).contains("token"))return;
        if(!Roster.working(c)||Duty.refresh())return;
        try{c.startForegroundService(new Intent(c,Duty.class));}
        catch(Exception e){Store.status=Lang.t("Откройте приложение для запуска службы");retry(c);}
    }
    public void onReceive(Context c,Intent i){
        if(BluetoothAdapter.ACTION_STATE_CHANGED.equals(i.getAction())){
            int state=i.getIntExtra(BluetoothAdapter.EXTRA_STATE,-1);
            if(state!=BluetoothAdapter.STATE_ON&&state!=BluetoothAdapter.STATE_OFF)return;
        }
        schedule(c);
        if(i.getAction()==null)Reminders.schedule(c);
    }
}
