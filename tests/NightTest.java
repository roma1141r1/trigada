package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
class NightTest {
    static final ZoneId z=ZoneId.of("Asia/Yekaterinburg");
    static final LocalDate d=Rotation.FIRST;
    static final Rotation r=new Rotation(d.toEpochDay(),30,30);
    static long at(int day,int h){return Shift.at(d.plusDays(day),h*60,z);}
    static Job start(Person p,long t){
        p.start("Ремонт",t);Job j=p.active();j.zone=z.getId();j.setRotation(r,t);return j;
    }
    public static void main(String[] args)throws Exception{
        Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);
        assert IdleRules.DEFAULT.equals("Планирование рабочего времени");
        for(int m=0;m<1440;m++){
            long t=Shift.at(d,m,z);
            assert Shift.sync(t,z,r,true,p);
            assert Shift.sync(t,z,r,false,p)==(m>=480&&m<1080);
            assert !Shift.sync(Shift.at(d.plusDays(30),m,z),z,r,true,p);
        }
        Job j=start(p,at(0,17));
        assert j.paused(at(0,18))&&!Shift.sync(at(0,18),z,r,false,p);
        j.resumeNight(at(0,19));
        assert Shift.sync(at(0,20),z,r,false,p);
        assert IdleRules.deadline(p,at(0,20),z,r,0)==0;
        Job k=start(p,at(0,20));k.resumeNight(k.begin);
        j.setManual(true,at(0,21),false);
        assert Shift.sync(at(0,21),z,r,false,p);
        p.finish(2,at(0,22));
        assert !Shift.sync(at(0,22),z,r,false,p);
        j.resumeNight(at(0,23));
        assert Shift.sync(at(1,1),z,r,false,p);
        assert j.elapsed(at(1,9)).equals("13:00:00"):j.elapsed(at(1,9));
        assert j.paused(at(1,10));
        assert new Timeline(p,d,at(1,9)).nightBusy==4*3600000L;
        assert new Timeline(p,d.plusDays(1),at(1,9)).nightBusy==8*3600000L;
        Job last=start(p,at(29,23));last.resumeNight(last.begin);
        assert last.paused(at(30,0))&&last.elapsed(at(30,4)).equals("01:00:00");
        assert !Shift.sync(at(30,0),z,r,false,p);
        System.out.println("Night timers, parallel tasks, chart, idle, admin and worker schedules OK");
    }
}
