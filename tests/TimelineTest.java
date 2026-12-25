package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Timeline.*;
class TimelineTest {
    static LocalDate d=LocalDate.of(2026,12,22);
    static ZoneId z=ZoneId.of("Asia/Yekaterinburg");
    static Rotation r=new Rotation(Rotation.FIRST.toEpochDay(),30,30);
    static long t(int hour,int min){return Shift.at(d,hour*60+min,z);}
    static Job job(String title,long start){
        Job j=new Job(title,start,0);j.zone=z.getId();j.setRotation(r,start);return j;
    }
    public static void main(String[] args)throws Exception{
        Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);
        Job pump=job("Насос",t(8,0));p.jobs.add(pump);
        pump.setManual(true,t(9,0),false);pump.setManual(false,t(9,30),false);
        pump.resumeCoffee(t(10,15));pump.setManual(true,t(11,45),false);
        pump.setManual(false,t(13,45),false);pump.end=t(18,0);
        Timeline chart=new Timeline(p,d,t(19,0));
        assert chart.busy==375*60000L:Timeline.time(chart.busy);
        assert chart.busy==pump.counted(pump.end);
        long[] durations=new long[6];
        for(Span s:chart.rows.get(0).spans)durations[s.kind]+=s.end-s.start;
        assert durations[PAUSE]==60*60000&&durations[EXTRA]==15*60000&&durations[LUNCH]==90*60000&&durations[COFFEE]==75*60000;
        Job parallel=job("Датчик",t(8,30));parallel.end=t(9,45);p.jobs.add(parallel);
        chart=new Timeline(p,d,t(19,0));assert chart.busy==405*60000L;
        Book b=new Book();b.put(p.id,p);Book copy=unpack(b.pack());
        assert Arrays.equals(b.pack(),copy.pack());
        assert new Timeline(copy.get(p.id),d,t(19,0)).busy==chart.busy;
        pump.marks.clear();assert new Timeline(p,d,t(19,0)).partial;
        p.jobs.clear();Job multi=job("Двигатель",t(17,45));p.jobs.add(multi);
        long tomorrow=t(9,45)+86400000L;
        assert new Timeline(p,d,tomorrow).busy==900000L;
        assert new Timeline(p,d.plusDays(1),tomorrow).busy==6300000L;
        assert new Timeline(p,LocalDate.of(2027,1,20),tomorrow+86400000L*60).rows.isEmpty();
        Random rnd=new Random(22);
        for(int i=0;i<400;i++){
            Job j=job("Проверка",t(8,0));p.jobs.clear();p.jobs.add(j);
            for(long at=t(8,0)+30000;at<t(18,0);at+=15000+rnd.nextInt(1800000)){
                int phase=Shift.phase(at,z);
                if(j.manualSince!=0)j.setManual(false,at,true);
                else if(j.paused(at)&&Shift.coffee(phase))j.resumeCoffee(at);
                else j.setManual(true,at,false);
                assert new Timeline(p,d,at).busy==j.counted(at);
            }
            assert new Timeline(p,d,t(18,0)).busy==j.counted(t(18,0));
        }
        System.out.println("OK: overlap, coffee, pauses, archive, rollover, 400 time histories");
    }
}
