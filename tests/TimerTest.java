package ru.brigada.work;
import java.time.*;
import java.util.*;
import java.io.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Shared.*;
class TimerTest {
    static long t=Shift.at(Rotation.FIRST,540,ZoneId.of("UTC"));
    static Job start(Person p,String s,long at){
        p.start(s,at);Job j=p.active();j.zone="UTC";j.setRotation(new Rotation(Rotation.FIRST.toEpochDay(),0,0),at);return j;
    }
    public static void main(String[] args)throws Exception{
        Book b=new Book();
        Person a=SharedTest.person(b,"Роман"),v=SharedTest.person(b,"Виталий"),c=SharedTest.person(b,"Иван");
        Job j=start(a,"Диагностика",t);j.crew.put(v.id,v.name);j.setManual(true,t+7000,false);
        Job other=start(v,"Насос",t+10000);
        Job hold=start(a,"Ещё",t+11000);hold.crew.put(v.id,v.name);hold.setManual(true,t+12000,false);
        Job done=start(v,"Архив",t+13000);v.finish(2,t+14000);
        List<Entry> all=ordered(b,v.id,t+15000,true);
        assert all.size()==4&&all.get(0).job==other&&all.get(1).job==hold&&all.get(2).job==j&&all.get(3).job==done;
        assert all.get(2).number==1&&all.get(2).owner==a;
        AuthTest.reject(()->control(b,c.id,a.id,1,t,RESUME,t+16000,null));
        Book remote=unpack(b.pack());
        control(remote,v.id,a.id,1,t,RESUME,t+17000,null);
        b.merge(unpack(remote.pack()),a.id);
        assert j.manualSince!=0;
        Book display=view(b);Job q=display.get(a.id).jobs.get(1);
        assert !q.paused(t+20000)&&q.counted(t+20000)==10000;
        assert involved(display,v.id).activeCount(t+20000)==2;
        assert ordered(display,v.id,t+20000,false).get(1).job==q;
        control(b,a.id,a.id,1,t,PAUSE,t+21000,null);
        control(b,v.id,a.id,1,t,RESUME,t+24000,null);
        control(b,v.id,a.id,1,t,FINISH,t+30000,null);
        q=view(unpack(b.pack())).get(a.id).jobs.get(1);
        assert q.end==t+30000&&q.counted(q.end)==17000;
        AuthTest.reject(()->control(b,a.id,a.id,1,t,RESUME,t+31000,null));
        control(b,v.id,a.id,2,hold.begin,COFFEE,t+3600000,null);
        assert !view(b).get(a.id).active().paused(t+3600001);
        long night=t+36000000L;
        control(b,v.id,a.id,2,hold.begin,NIGHT,night,null);
        assert !view(b).get(a.id).active().paused(night+1000);
        control(b,a.id,a.id,2,hold.begin,ROSTER,night+1000,new Rotation(Rotation.FIRST.toEpochDay(),30,30));
        assert view(b).get(a.id).active().rotation.work==30;
        edit(b,a.id,a.id,2,view(b).get(a.id).active(),"Ещё",Collections.emptyMap(),night+2000);
        AuthTest.reject(()->control(b,v.id,a.id,2,hold.begin,FINISH,night+3000,null));
        Link link=new Link(new ByteArrayInputStream(new byte[16]),new ByteArrayOutputStream(),code());
        ByteArrayOutputStream out=new ByteArrayOutputStream();DataOutputStream old=new DataOutputStream(out);
        old.writeUTF(Link.CREW);old.writeLong(3);
        assert link.delta(b,out.toByteArray()).keySet().equals(Collections.singleton(c.id));
        assert link.delta(b,link.versions(new Book())).size()==3;
        System.out.println("OK: shared control, 7s resume, stable job IDs, status and date order, relay, night, removal");
    }
}
