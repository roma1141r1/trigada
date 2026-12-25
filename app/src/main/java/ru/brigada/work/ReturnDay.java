package ru.brigada.work;
import android.app.*;
import android.app.job.*;
import android.content.*;
import java.time.*;

public final class ReturnDay extends BroadcastReceiver {
    static final int ID=707;
    static void plan(Context c,long target){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        PendingIntent pi=PendingIntent.getBroadcast(c,ID,new Intent(c,ReturnDay.class),Reminders.FLAGS);
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        if(target==0){am.cancel(pi);jobs.cancel(ID);return;}
        long wait=Math.max(1,target-System.currentTimeMillis());
        // Persistent fallback if a restart clears the platform alarm during time off.
        jobs.schedule(new JobInfo.Builder(ID,new ComponentName(c,Backup.class)).setPersisted(true)
            .setMinimumLatency(wait+30000L).setOverrideDeadline(wait+90000L).build());
        if(am.canScheduleExactAlarms())try{
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(target,Reminders.show(c)),pi);return;
        }catch(SecurityException ignored){}
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,target,pi);
    }
    static void restore(Context c){
        Exchange.schedule(c);
        if(Roster.working(c))Reminders.schedule(c);
    }
    public void onReceive(Context c,Intent i){restore(c);}
    public static final class Backup extends JobService {
        public boolean onStartJob(JobParameters p){
            new android.os.Handler(getMainLooper()).post(()->restore(this));
            return false;
        }
        public boolean onStopJob(JobParameters p){return false;}
    }
}
