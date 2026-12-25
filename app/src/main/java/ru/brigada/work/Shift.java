package ru.brigada.work;
import java.time.*;
import java.util.*;
final class Shift {
    static final LocalDate THIRD=LocalDate.of(2026,12,22);
    static final long OLD_DAY=450*60000L,BREAK=30*60000L;
    static final int[] edges={480,600,630,720,810,900,930,1020,1050,1080};
    static final int[] events={480,600,630,900,930,1020,1050,1080};
    static final String[] names={"Начало рабочего дня","Начало кофе-тайма","Конец кофе-тайма","Начало кофе-тайма","Конец кофе-тайма","Начало кофе-тайма","Конец кофе-тайма","Конец рабочего дня"};
    static final String[] label={"До смены · начало в 08:00","Работа до 10:00","Кофе-тайм до 10:30","Работа до 12:00","Обед до 13:30","Работа до 15:00","Кофе-тайм до 15:30","Работа до 17:00","Кофе-тайм до 17:30","Работа до 18:00","Смена окончена · начало в 08:00"};
    static int phase(long t,ZoneId zone){
        ZonedDateTime z=Instant.ofEpochMilli(t).atZone(zone);
        int minute=z.getHour()*60+z.getMinute(),i=0;
        while(i<edges.length&&minute>=edges[i])i++;
        if(i==8&&z.toLocalDate().isBefore(THIRD))return 9;
        return i;
    }
    static boolean exchangeTime(long t,ZoneId zone){int p=phase(t,zone);return p>0&&p<edges.length;}
    static boolean sync(long now,ZoneId zone,Rotation cycle,boolean admin,Wire.Person local){
        if(!cycle.working(now,zone))return false;
        if(admin||exchangeTime(now,zone))return true;
        if(local!=null)for(Wire.Job j:local.jobs)
            if(j.end==0&&j.begin<=now&&j.overrideFrom<=now&&now<j.overrideUntil
                &&night(phase(now,j.zoneId()))&&!j.paused(now))return true;
        return false;
    }
    static int now(){return phase(System.currentTimeMillis(),ZoneId.systemDefault());}
    static boolean coffee(int phase){return phase==2||phase==6||phase==8;}
    static long at(LocalDate d,int minute,ZoneId z){
        return d.atTime(minute/60,minute%60).atZone(z).toInstant().toEpochMilli();
    }
    static boolean night(int p){return p==0||p==edges.length;}
    static long nightEnd(long t,ZoneId z,Rotation r){
        int p=phase(t,z);
        if(!night(p))return 0;
        LocalDate day=Instant.ofEpochMilli(t).atZone(z).toLocalDate();
        if(r!=null&&!r.working(day))return 0;
        if(p==edges.length)day=day.plusDays(1);
        return at(day,r!=null&&!r.working(day)?0:480,z);
    }
    static long coffeeEnd(long t,ZoneId z){
        int p=phase(t,z);
        return coffee(p)?at(Instant.ofEpochMilli(t).atZone(z).toLocalDate(),edges[p],z):0;
    }
    static String countdown(long now,ZoneId z){
        long end=coffeeEnd(now,z);
        if(end<=now)return "";
        long seconds=(end-now+999)/1000;
        return String.format(Locale.ROOT,Lang.t("Кофе-тайм   %02d:%02d"),seconds/60,seconds%60);
    }
    static long workClock(long t,ZoneId z){
        long days=Instant.ofEpochMilli(t).atZone(z).toLocalDate().toEpochDay();
        return days*OLD_DAY-Math.max(0,days-THIRD.toEpochDay())*BREAK+today(t,z);
    }
    static long today(long t,ZoneId z){
        ZonedDateTime date=Instant.ofEpochMilli(t).atZone(z);
        long ms=date.toLocalTime().toNanoOfDay()/1000000L;
        long total=date.toLocalDate().isBefore(THIRD)?Math.max(0,Math.min(ms,1050*60000L)-1020*60000L):0;
        for(int i=0;i<edges.length;i+=2)
            total+=Math.max(0,Math.min(ms,edges[i+1]*60000L)-edges[i]*60000L);
        return total;
    }
    static long next(long now,int event,int lead,ZoneId z){
        LocalDate d=Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        int m=events[event]-lead;long t=at(d,m,z);
        return t>now?t:at(d.plusDays(1),m,z);
    }
    static boolean validSession(long since,long now,int boot,int current){
        return boot>=0&&boot==current&&since>=0&&now>=since&&now-since<3600000L;
    }
}
