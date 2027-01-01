package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
class PastJobTest {
    static final LocalDate d=LocalDate.of(2027,1,1);
    static final ZoneId z=ZoneId.of("Asia/Yekaterinburg");
    static final Rotation r=new Rotation(d.toEpochDay(),30,30,new Hours(420,1140));
    static long t(int m){return Shift.at(d,m,z);}
    static long min(int m){return m*60000L;}
    static Job add(Person p,int a,int b,boolean subtract)throws Exception{
        return PastJob.add(p,"Repair",t(a),t(b),t(3000),subtract,z,r,Collections.emptyMap());
    }
    public static void main(String[] args)throws Exception{
        Book b=new Book();
        Person me=SharedTest.person(b,"Owner"),peer=SharedTest.person(b,"Crew");
        me.start("Live",t(900));Job live=me.active();live.zone=z.getId();live.setRotation(r,t(900));
        long before=live.counted(t(995));long revision=me.rev;
        Job job=PastJob.add(me,"Pump",t(570),t(830),t(995),false,z,r,Collections.singletonMap(peer.id,peer.name));
        assert job.elapsed(job.end).equals("04:20:00");
        assert me.rev==revision+1&&me.at==t(995)&&me.active()==live&&me.running()==1;
        assert live.counted(t(995))==before&&live.end==0;
        assert Shared.ordered(b,me.id,t(995),true).get(0).number==1;
        assert Shared.ordered(b,peer.id,t(995),false).isEmpty();
        assert Shared.ordered(b,peer.id,t(995),true).get(0).number==2;
        Book copy=unpack(b.pack());
        assert Arrays.equals(b.pack(),copy.pack());
        assert PastJob.isPast(copy.get(me.id).jobs.get(0));
        Timeline line=new Timeline(copy.get(me.id),d,t(995));
        assert line.busy==min(260)+before;
        assert new DayLine(line,r.hours,z).at(t(785)).kind==Timeline.EXTRA;
        Person other=SharedTest.person(b,"Other");
        Job normal=add(other,570,830,true);
        assert normal.elapsed(normal.end).equals("02:20:00");
        assert new Timeline(other,d,t(995)).busy==min(140);
        add(other,590,645,true);
        assert new Timeline(other,d,t(995)).busy==min(140);
        Job night=add(other,1380,1920,false);
        assert night.elapsed(night.end).equals("09:00:00");
        assert new Timeline(other,d,t(3000)).nightBusy==min(60);
        Timeline next=new Timeline(other,d.plusDays(1),t(3000));
        assert next.nightBusy==min(420)&&next.busy==min(60);
        int count=other.jobs.size();
        for(int[] pair:new int[][]{{600,600},{620,600},{600,3001},{601,625}}){
            try{add(other,pair[0],pair[1],true);throw new AssertionError();}
            catch(IllegalArgumentException ok){}
        }
        assert other.jobs.size()==count;
        assert add(other,601,625,false).carried==min(24);
        assert PastJob.breaks(t(0),t(2880),z,r.hours)==min(360);
        System.out.println("OK: past jobs, breaks, midnight, shared history, active timers and validation");
    }
}
