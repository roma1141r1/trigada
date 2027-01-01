package ru.brigada.work;
import java.util.*;
import java.time.*;
import static ru.brigada.work.Wire.*;
class HoursTest {
 static LocalDate day=LocalDate.of(2027,1,1);
 static ZoneId zone=ZoneId.of("Asia/Yekaterinburg");
 static long t(int m){return Shift.at(day,m,zone);}
 public static void main(String[] args)throws Exception{
    Rotation r=new Rotation(day.toEpochDay(),30,30,new Hours(420,1140));
    Person p=new Person(UUID.randomUUID().toString(),"Tester",1,1);
    p.start(IdleRules.DEFAULT,t(425));Job planning=p.active();planning.zone=zone.getId();planning.setRotation(r,t(425));
    assert Briefing.due(p,r,zone,t(434),435,t(400),-1)==0;
    long start=Briefing.due(p,r,zone,t(436),435,t(400),-1);
    assert start==t(435);
    Briefing.begin(p,r,zone,start,planning.begin);
    Job job=p.active();
    assert planning.end==start&&job.title.equals(Briefing.TITLE);
    assert Briefing.due(p,r,zone,t(450),435,t(400),-1)==0;
    assert job.elapsed(t(465)).equals("00:30:00");
    assert job.elapsed(t(1140)).equals("08:45:00"):job.elapsed(t(1140));
    assert job.paused(t(1140))&&!job.paused(t(1139));
    assert !Shift.sync(t(419),zone,r,false,p)&&Shift.sync(t(1100),zone,r,false,p);
    assert r.next(t(400),0,5,zone)==t(415)&&r.next(t(400),7,1,zone)==t(1139);
    assert IdleRules.until(t(1100),zone,r)==t(1140);
    assert Briefing.due(p,r,zone,t(435+30*1440),435,t(400),-1)==0;
    Book book=new Book();book.put(p.id,p);
    Book copy=unpack(book.pack());assert Arrays.equals(copy.pack(),book.pack());
    assert copy.get(p.id).active().elapsed(t(1140)).equals("08:45:00");
    assert copy.get(p.id).customHours();
    Timeline chart=new Timeline(p,day,t(1140));assert chart.busy==535*60000L:chart.busy;
    DayLine line=new DayLine(chart,r.hours,zone);
    assert line.parts.stream().filter(x->x.kind==Timeline.COFFEE).count()==3;
    assert line.at(t(735)).kind==Timeline.LUNCH;
    assert line.at(t(600)).kind==Timeline.COFFEE;
    assert line.at(t(435)).jobs.get(0).job==job;
    assert line.from==t(420)&&line.to==t(1140);
    p.start("Parallel",t(450));Job other=p.active();other.zone=zone.getId();other.setRotation(r,t(450));other.end=t(500);
    chart=new Timeline(p,day,t(1140));assert chart.busy==535*60000L;
    line=new DayLine(chart,r.hours,zone);assert line.at(t(475)).jobs.size()==2;
    job.end=t(1140);
    assert Briefing.due(p,r,zone,t(1100),450,t(400),day.toEpochDay())==0;
    assert Briefing.due(p,r,zone,t(435+1440),435,t(400),day.toEpochDay())==t(435+1440);
    Job j=new Job("x",t(420),0);j.zone=zone.getId();j.setRotation(r,t(420));
    j.setRotation(r.withHours(Hours.DEFAULT),t(520));
    assert j.counted(t(1080))==480*60000L;
    Person q=new Person(p.id,"q",1,1);q.jobs.add(j);
    assert new Timeline(q,day,t(1080)).busy==j.counted(t(1080));
    for(int s:new int[]{0,420,480,610,700,900})for(int end:new int[]{960,1035,1080,1140,1439}){
        Hours h=new Hours(s,end);long work=0;
        for(int m=0;m<1440;m++)if(h.phase(m,false)%2==1)work+=60000L;
        assert h.length==work;
        Rotation cycle=r.withHours(h);
        assert cycle.clock(t(1440),zone)-cycle.clock(t(0),zone)==work;
    }
    Book b=new Book();Person owner=SharedTest.person(b,"Owner"),member=SharedTest.person(b,"Member");
    owner.start("Check",t(490));Job shared=owner.active();shared.zone=zone.getId();
    shared.setRotation(r.withHours(Hours.DEFAULT),shared.begin);
    shared.crew.put(member.id,member.name);
    Shared.control(b,owner.id,owner.id,1,shared.begin,Shared.ROSTER,t(515),r);
    Shared.control(b,member.id,owner.id,1,shared.begin,Shared.PAUSE,t(1100),null);
    Job result=Shared.view(unpack(b.pack())).get(owner.id).active();
    assert result.hours().end==1140&&result.manualSince==t(1100);
    assert result.counted(t(1120))==430*60000L;
    Link link=new Link(new java.io.ByteArrayInputStream(new byte[16]),new java.io.ByteArrayOutputStream(),code());
    java.io.ByteArrayOutputStream old=new java.io.ByteArrayOutputStream();
    java.io.DataOutputStream data=new java.io.DataOutputStream(old);
    data.writeUTF(Link.CREW);data.writeLong(6);
    assert !link.delta(b,old.toByteArray()).containsKey(owner.id);
    assert link.delta(b,link.versions(new Book())).containsKey(owner.id);
    System.out.println("OK: custom shifts, briefing, overlaps, breaks, history and wire round trips");
 }
}
