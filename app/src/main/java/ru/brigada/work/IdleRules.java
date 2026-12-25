package ru.brigada.work;
import java.time.*;
import static ru.brigada.work.Wire.*;
final class IdleRules {
    static final long WAIT=300000L;
    static final String DEFAULT="Планирование рабочего времени";
    static long until(long now,ZoneId z,Rotation r){
        int phase=Shift.phase(now,z);
        if((phase&1)==0||!r.working(now,z))return 0;
        LocalDate day=Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        return Shift.at(day,day.isBefore(Shift.THIRD)&&phase==7?1080:Shift.edges[phase],z);
    }
    static long afterCoffee(Person p,long now,ZoneId z,Rotation r,long pending){
        if(pending<=0||now<pending||Shift.coffeeEnd(pending-1,z)!=pending)return 0;
        long end=until(now,z,r);
        if(end==0||end!=until(pending,z,r)||p.activeCount(now)!=0)return 0;
        return pending;
    }
    static long deadline(Person p,long now,ZoneId zone,Rotation r,long last){
        long end=until(now,zone,r);
        if(end==0||p.activeCount(now)>0)return 0;
        long since=last-WAIT;
        if(last>0&&since<=now&&until(since,zone,r)==end)return last;
        return now+WAIT;
    }
    static boolean close(Person p,long marker,long now){
        if(marker<=0)return false;
        for(int i=0;i<p.jobs.size();i++){
            Job j=p.jobs.get(i);
            if(j.begin!=marker||j.end!=0)continue;
            long stop=until(marker,j.zoneId(),j.rotation);
            p.finish(p.jobs.size()-i,Math.min(now,stop));return true;
        }
        return false;
    }
    static boolean mustClose(Person p,long marker,long now){
        if(marker<=0)return false;
        for(Job j:p.jobs)if(j.begin==marker&&j.end==0){
            if(now>=until(marker,j.zoneId(),j.rotation))return true;
            for(Job other:p.jobs)if(other!=j&&other.end==0&&!other.paused(now))return true;
            return false;
        }
        return true;
    }
}
