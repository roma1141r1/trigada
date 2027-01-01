package ru.brigada.work;
import java.time.*;
import static ru.brigada.work.Wire.*;

final class Briefing {
    static final String TITLE="Планёрка";
    static long due(Person p,Rotation r,ZoneId z,long now,int minute,long enabledAt,long lastDay){
        LocalDate day=Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        if(minute<0||minute>=1440||!r.working(day)||day.toEpochDay()==lastDay)return 0;
        long start=Shift.at(day,minute,z);
        if(start<enabledAt||start>now||now>=Shift.at(day,r.hours.end,z)||r.hours.phase(start,z)%2==0)return 0;
        for(Job j:p.jobs)if(j.title.equals(TITLE)&&(j.end==0||j.end>=start||j.begin==start))return 0;
        return start;
    }
    static void begin(Person p,Rotation r,ZoneId z,long when,long marker){
        IdleRules.close(p,marker,when);
        p.start(TITLE,when);
        Job j=p.jobs.get(0);
        j.zone=z.getId();j.setRotation(r,when);
    }
}
