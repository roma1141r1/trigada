package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Timeline.*;

// One segment per interval. Parallel work shares one width on the time axis.
final class DayLine {
    static final int EMPTY=6,NIGHT=7;
    static final class Part {
        final long start;
        long end;
        final int kind;
        final List<Row> jobs;
        Part(long s,long e,int k,List<Row> r){start=s;end=e;kind=k;jobs=r;}
    }
    final List<Part> parts=new ArrayList<>();
    final ZoneId zone;
    final long from,to;
    final TreeMap<Long,List<Runnable>> changes=new TreeMap<>();
    final Map<Row,Integer> active=new LinkedHashMap<>();
    void edge(long at){changes.computeIfAbsent(at,k->new ArrayList<>());}
    void insert(Row r,boolean night){
        for(Span s:r.spans){
            edge(s.start);edge(s.end);
            changes.get(s.start).add(()->active.put(r,night?NIGHT:s.kind));
            changes.get(s.end).add(()->active.remove(r));
        }
    }
    DayLine(Timeline chart,Hours h,ZoneId z){
        zone=z;
        long left=Shift.at(chart.date,h.start,z),right=Shift.at(chart.date,h.end,z);
        edge(left);edge(right);
        for(int m:Shift.edges){
            long t=Shift.at(chart.date,m,z);
            if(t>left&&t<right)edge(t);
        }
        for(Row r:chart.rows)insert(r,false);
        for(Row r:chart.nights)insert(r,true);
        from=changes.firstKey();to=changes.lastKey();
        for(Map.Entry<Long,List<Runnable>> e:changes.entrySet()){
            long t=e.getKey();Long end=changes.higherKey(t);if(end==null)break;
            for(Runnable change:e.getValue())change.run();
            int p=h.phase(t,z);
            int kind=Shift.coffee(p)?COFFEE:p==4?LUNCH:EMPTY;
            ArrayList<Row> jobs=new ArrayList<>(),paused=new ArrayList<>();
            for(Map.Entry<Row,Integer> item:active.entrySet()){
                int k=item.getValue();
                if(k==WORK||k==EXTRA||k==NIGHT){
                    jobs.add(item.getKey());
                    kind=kind==EXTRA||k==EXTRA?EXTRA:k;
                }else if(k==PAUSE||k==UNKNOWN){
                    paused.add(item.getKey());
                    if(kind==EMPTY)kind=k;
                }else if(jobs.isEmpty())kind=k;
            }
            if(jobs.isEmpty()&&(kind==PAUSE||kind==UNKNOWN))jobs=paused;
            Part last=parts.isEmpty()?null:parts.get(parts.size()-1);
            if(last!=null&&kind==last.kind&&last.jobs.equals(jobs))last.end=end;
            else parts.add(new Part(t,end,kind,jobs));
        }
        changes.clear();active.clear();
    }
    Part at(long t){
        for(Part p:parts)if(t>=p.start&&t<p.end)return p;
        return null;
    }
}
