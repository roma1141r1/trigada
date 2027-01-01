package ru.brigada.work;
import android.content.*;
import java.time.*;

final class Roster {
    static Rotation get(Context c){return read(Accounts.prefs(c));}
    static Rotation read(SharedPreferences p){
        return Rotation.configured(p.getLong("anchor",Rotation.FIRST.toEpochDay()),p.getInt("onDays",30),p.getInt("offDays",30),p.contains("rotation17")).withHours(new Hours(p.getInt("dayStart",480),p.getInt("dayEnd",1080)));
    }
    static boolean working(Context c){return get(c).working(LocalDate.now());}
    static String info(Context c){return get(c).describe(LocalDate.now());}
    static void receiver(Context c,Class<?> type,boolean enabled){
        android.content.pm.PackageManager pm=c.getPackageManager();
        ComponentName name=new ComponentName(c,type);
        int state=enabled?0:2;
        if(pm.getComponentEnabledSetting(name)!=state)pm.setComponentEnabledSetting(name,state,android.content.pm.PackageManager.DONT_KILL_APP);
    }
    static boolean schedule(Context c){
        Rotation rotation=get(c);LocalDate today=LocalDate.now();
        boolean on=rotation.working(today);
        LocalDate boundary=rotation.change(today);
        if(on){
            receiver(c,Exchange.class,true);receiver(c,Reminders.class,true);
            ReturnDay.plan(c,0);
            Exchange.alarm(c,4,boundary.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        }else{
            ReturnDay.plan(c,Shift.at(boundary,Exchange.admin(c)?0:Math.max(0,rotation.hours.start-10),ZoneId.systemDefault()));
            for(int code=1;code<=6;code++)Exchange.alarm(c,code,0);
            Idle.cancel(c);Store.status=Lang.t("Межвахта");
            c.stopService(new Intent(c,Duty.class));
            Reminders.cancelAll(c);
            receiver(c,Exchange.class,false);receiver(c,Reminders.class,false);
        }
        return on;
    }
}
