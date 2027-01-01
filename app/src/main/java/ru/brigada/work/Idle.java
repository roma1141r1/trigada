package ru.brigada.work;
import android.app.*;
import android.content.*;
import android.os.*;
import java.time.*;
import static ru.brigada.work.Wire.*;
final class Idle {
    static volatile long due;
    static final int ID=713;
    static long scheduled=-1,notified=-1;
    static void plan(Context c,long when){
        if(scheduled==when)return;
        Exchange.alarm(c,5,when);scheduled=when;
    }
    static void notifyChoice(Context c,long deadline){
        if(notified==deadline)return;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(deadline==0){nm.cancel(ID);notified=0;return;}
        if(!Reminders.allowed(c))return;
        NotificationChannel channel=new NotificationChannel("idle13",Lang.t("Выбор занятия"),NotificationManager.IMPORTANCE_DEFAULT);
        channel.setShowBadge(false);channel.setSound(null,null);channel.enableVibration(false);nm.createNotificationChannel(channel);
        Notification n=new Notification.Builder(c,"idle13").setSmallIcon(c.getApplicationInfo().icon)
            .setContentTitle(Lang.t("Нет активных работ · выберите занятие"))
            .setContentText(Lang.t("Без выбора появится запись «Планирование рабочего времени». Откройте «Тригаду»."))
            .setWhen(deadline).setUsesChronometer(true).setChronometerCountDown(true)
            .setContentIntent(Reminders.show(c)).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setTimeoutAfter(Math.max(1,deadline-System.currentTimeMillis())).build();
        nm.notify(ID,n);notified=deadline;
    }
    static void cancel(Context c){
        due=0;plan(c,0);notifyChoice(c,0);
        Accounts.prefs(c).edit().remove("idleDeadline").remove("coffeeResume").apply();
    }
    static void evaluate(Context c)throws Exception{
        synchronized(Store.class){
            long now=System.currentTimeMillis();
            ZoneId z=ZoneId.systemDefault();Rotation r=Roster.get(c);
            long marker=Store.pref.getLong("idleJob",0);
            int brief=Store.pref.getInt("briefMinute",-1);
            if(brief>=0){
                long when=Briefing.due(Store.book.get(Store.id),r,z,now,brief,
                    Store.pref.getLong("briefEnabled",0),Store.pref.getLong("briefLast",Long.MIN_VALUE));
                if(when!=0){
                    Book copy=Store.snapshot();
                    Briefing.begin(copy.get(Store.id),r,z,when,marker);
                    Store.save(copy);
                    Store.pref.edit().putLong("briefLast",Instant.ofEpochMilli(when).atZone(z).toLocalDate().toEpochDay())
                        .remove("idleJob").remove("idleDeadline").remove("coffeeResume").apply();
                    marker=0;
                }
            }
            long pending=Store.pref.getLong("coffeeResume",0);
            long coffeeEnd=r.working(now,z)?Shift.coffeeEnd(now,z):0;
            Wire.Person p=Shared.involved(Store.book,Store.id);
            if(IdleRules.mustClose(p,marker,now)){
                if(marker>0&&pending==0){
                    long stop=IdleRules.until(marker,z,r);
                    if(stop>0&&now>=stop)pending=Shift.coffeeEnd(stop,z);
                }
                Book b=Store.snapshot();p=b.get(Store.id);
                if(IdleRules.close(p,marker,now))Store.save(b);
                Store.pref.edit().remove("idleJob").apply();marker=0;
            }
            p=Shared.involved(Store.book,Store.id);
            if(coffeeEnd>0){
                if(Store.pref.getLong("coffeeResume",0)!=coffeeEnd)
                    Store.pref.edit().putLong("coffeeResume",coffeeEnd).apply();
            }else if(pending>0){
                long resume=IdleRules.afterCoffee(p,now,z,r,pending);
                if(resume!=0){
                    Store.startIdle(IdleRules.DEFAULT,resume);
                    marker=resume;p=Shared.involved(Store.book,Store.id);
                }
                Store.pref.edit().remove("coffeeResume").apply();
            }
            long previous=Store.pref.getLong("idleDeadline",0);
            long deadline=IdleRules.deadline(p,now,z,r,previous);
            if(deadline!=0&&deadline<=now){
                Store.startIdle(IdleRules.DEFAULT,deadline);
                marker=deadline;deadline=0;
            }
            if(previous!=deadline)Store.pref.edit().putLong("idleDeadline",deadline).apply();
            due=deadline;
            long boundary=IdleRules.until(now,z,r);
            long wake=deadline!=0?Math.min(boundary,deadline):marker!=0?boundary:0;
            plan(c,coffeeEnd>0?coffeeEnd:wake);notifyChoice(c,due);
        }
    }
    static boolean choose(Context c,String title)throws Exception{
        synchronized(Store.class){
            evaluate(c);
            if(due==0)return false;
            Store.startIdle(title,System.currentTimeMillis());evaluate(c);return true;
        }
    }
}
