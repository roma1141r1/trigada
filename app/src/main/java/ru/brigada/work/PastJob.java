package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Timeline.*;

final class PastJob {
    // A closed interval is fully accounted for at its end. A schedule-free
    // mark records the user's choice even on a previous rotation.
    static boolean isPast(Job j){
        return j.end>j.begin&&j.rotation!=null&&j.checkpoint==j.end&&j.carried>0
            &&j.marks.size()==1&&j.marks.get(0).at==j.begin&&j.marks.get(0).cycle==null;
    }
    static long breaks(long start,long end,ZoneId z,Hours h){
        if(start>=end)return 0;
        long total=0;
        LocalDate last=Instant.ofEpochMilli(end-1).atZone(z).toLocalDate();
        for(LocalDate d=Instant.ofEpochMilli(start).atZone(z).toLocalDate();!d.isAfter(last);d=d.plusDays(1)){
            for(int i=1;i<=7;i+=2){
                if(i==7&&d.isBefore(Shift.THIRD))continue;
                int l=Math.max(h.start,Shift.edges[i]),r=Math.min(h.end,Shift.edges[i+1]);
                if(l<r)total+=Math.max(0,Math.min(end,Shift.at(d,r,z))-Math.max(start,Shift.at(d,l,z)));
            }
        }
        return total;
    }
    static Job add(Person p,String title,long start,long end,long now,boolean subtract,
                   ZoneId z,Rotation cycle,Map<String,String> people)throws java.io.IOException{
        title=title.trim();
        if(title.isEmpty()||title.length()>160||start<=0||end<=start||end>now)throw new IllegalArgumentException();
        Job j=new Job(title,start,end);
        j.assign(p.id,people);
        j.zone=z.getId();j.rotation=cycle;j.checkpoint=end;
        j.carried=end-start-(subtract?breaks(start,end,z,cycle.hours):0);
        if(j.carried<=0)throw new IllegalArgumentException();
        j.marks.add(new Mark(start,false,subtract?0:end,null));
        p.jobs.add(0,j);p.rev++;p.at=now;
        return j;
    }
    static void draw(Timeline chart,Job j,long start,long end,ZoneId z,List<Span> work,List<Span> nightWork){
        Row day=new Row(j),night=new Row(j);
        Hours h=j.hours();
        boolean subtract=j.marks.get(0).coffeeEnd==0;
        TreeSet<Long> cuts=new TreeSet<>();cuts.add(start);cuts.add(end);
        for(int m:new int[]{h.start,600,630,720,810,900,930,1020,1050,h.end}){
            long t=Shift.at(chart.date,m,z);
            if(t>start&&t<end)cuts.add(t);
        }
        long a=start;
        for(long b:cuts){
            if(a>=b)continue;
            int phase=h.phase(a,z);
            if(Shift.night(phase)){
                night.add(a,b,WORK);nightWork.add(new Span(a,b,WORK));
            }else{
                int kind=phase%2!=0?WORK:!subtract?EXTRA:phase==4?LUNCH:COFFEE;
                day.add(a,b,kind);
                if(kind==WORK||kind==EXTRA)work.add(new Span(a,b,WORK));
            }
            a=b;
        }
        if(!day.spans.isEmpty())chart.rows.add(day);
        if(night.worked>0)chart.nights.add(night);
    }
}
