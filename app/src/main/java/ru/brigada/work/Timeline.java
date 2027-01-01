package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;

final class Timeline {
    static final int WORK=0,PAUSE=1,COFFEE=2,LUNCH=3,UNKNOWN=4,EXTRA=5;
    static final String[] names={"Работа","Ручная пауза","Кофе","Обед","Нет детализации","Работа в перерыв"};
    static final class Span {
        final long start;long end;final int kind;
        Span(long from,long to,int k){start=from;end=to;kind=k;}
        boolean paid(){return kind==WORK||kind==EXTRA;}
    }
    static final class Row {
        final Job job;
        final List<Span> spans=new ArrayList<>();
        long worked;
        boolean partial;
        Row(Job j){job=j;}
        void add(long a,long b,int k){
            Span prev=spans.isEmpty()?null:spans.get(spans.size()-1);
            if(prev!=null&&prev.end==a&&prev.kind==k)prev.end=b;
            else spans.add(new Span(a,b,k));
            if(k==WORK||k==EXTRA)worked+=b-a;
            if(k==UNKNOWN)partial=true;
        }
    }
    final List<Row> nights=new ArrayList<>();
    long nightBusy;
    final List<Row> rows=new ArrayList<>();
    final List<Span> union=new ArrayList<>();
    final LocalDate date;
    long busy;
    boolean partial;
    Timeline(Person person,LocalDate day,long now){
        date=day;
        List<Span> work=new ArrayList<>(),nightWork=new ArrayList<>();
        for(Job j:person.jobs){
            ZoneId z=j.zoneId();
            long midnight=Shift.at(day,0,z),limit=Math.min(Shift.at(day.plusDays(1),0,z),j.end==0?now:j.end);
            if(PastJob.isPast(j)){
                long from=Math.max(j.begin,midnight);
                if(from<limit)PastJob.draw(this,j,from,limit,z,work,nightWork);
                continue;
            }
            if(j.begin<limit&&limit>midnight){
                Row night=new Row(j);
                for(int i=0;i<j.marks.size();i++){
                    Mark m=j.marks.get(i);
                    if(m.hold||m.coffeeEnd<=midnight||!Shift.night(Hours.of(m.cycle).phase(m.at,z)))continue;
                    long left=Math.max(midnight,m.at),right=Math.min(limit,m.coffeeEnd);
                    if(i+1<j.marks.size())right=Math.min(right,j.marks.get(i+1).at);
                    if(right>left){
                        night.add(left,right,WORK);
                        nightWork.add(new Span(left,right,WORK));
                    }
                }
                if(night.worked>0)nights.add(night);
            }
            long start=midnight,end=Shift.at(day.plusDays(1),0,z);
            long a=Math.max(j.begin,start),b=Math.min(j.end==0?now:j.end,end);
            if(a>=b)continue;
            Row row=slice(j,day,a,b,z);
            if(row.spans.isEmpty())continue;
            rows.add(row);partial|=row.partial;
            for(Span s:row.spans)if(s.paid())work.add(new Span(s.start,s.end,WORK));
        }
        rows.sort(Comparator.comparingLong(r->r.spans.get(0).start));
        nightBusy=merge(nightWork,new ArrayList<>());
        busy=merge(work,union);
    }
    static long merge(List<Span> work,List<Span> union){
        long busy=0;
        work.sort(Comparator.comparingLong(s->s.start));
        for(Span s:work){
            Span prev=union.isEmpty()?null:union.get(union.size()-1);
            if(prev==null||prev.end<s.start)union.add(s);
            else prev.end=Math.max(prev.end,s.end);
        }
        for(Span s:union)busy+=s.end-s.start;
        return busy;
    }
    static Row slice(Job j,LocalDate day,long a,long b,ZoneId zone){
        Row row=new Row(j);
        List<Mark> changes=j.marks;
        if(changes.isEmpty()&&!j.zone.isEmpty()){
            changes=new ArrayList<>();
            if(j.deduct==0&&j.extra==0&&(j.checkpoint==0||j.checkpoint==j.begin))
                changes.add(new Mark(j.begin,false,0,j.rotation));
            else if(j.checkpoint>j.begin&&j.deduct==0&&j.extra==0)
                changes.add(new Mark(j.checkpoint,false,0,j.rotation));
            if(j.overrideFrom>0)changes.add(new Mark(j.overrideFrom,false,j.overrideUntil,j.rotation));
            if(j.manualSince>0)changes.add(new Mark(j.manualSince,true,0,j.rotation));
            changes.sort(Comparator.comparingLong(m->m.at));
        }
        TreeSet<Long> cuts=new TreeSet<>();cuts.add(a);cuts.add(b);
        for(int minute:Shift.edges){long x=Shift.at(day,minute,zone);if(x>a&&x<b)cuts.add(x);}
        for(Mark m:changes){
            Hours h=Hours.of(m.cycle);
            long from=Shift.at(day,h.start,zone),to=Shift.at(day,h.end,zone);
            if(from>a&&from<b)cuts.add(from);
            if(to>a&&to<b)cuts.add(to);
            if(m.at>a&&m.at<b)cuts.add(m.at);
            if(m.coffeeEnd>a&&m.coffeeEnd<b)cuts.add(m.coffeeEnd);
        }
        int pos=0;Mark current=null;long left=a;
        for(long right:cuts){
            if(right==left)continue;
            while(pos<changes.size()&&changes.get(pos).at<=left)current=changes.get(pos++);
            int phase=(current==null?j.hours():Hours.of(current.cycle)).phase(left,zone);
            if(Shift.night(phase)){left=right;continue;}
            if(current==null)row.add(left,right,UNKNOWN);
            else if(current.cycle==null||current.cycle.working(day)){
                int kind=phase==4?LUNCH:Shift.coffee(phase)?
                    (!current.hold&&current.coffeeEnd>left?EXTRA:COFFEE):current.hold?PAUSE:WORK;
                row.add(left,right,kind);
            }
            left=right;
        }
        return row;
    }
    static String time(long ms){
        long s=ms/1000;return String.format(Locale.ROOT,"%02d:%02d:%02d",s/3600,s/60%60,s%60);
    }
}
