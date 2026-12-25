package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.IdleRules.*;
class IdleTest{
    static ZoneId z=ZoneId.of("Asia/Yekaterinburg");
    static LocalDate day=Rotation.FIRST;
    static Rotation r=new Rotation(day.toEpochDay(),30,30);
    static long t(int h,int m){return Shift.at(day,h*60+m,z);}
    static void start(Person p,String title,long time){
        p.start(title,time);Job job=p.jobs.get(0);job.zone=z.getId();job.setRotation(r,time);
    }
    public static void main(String[] args){
        Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);
        for(int minute=0;minute<1440;minute++){
            long now=t(0,minute);
            boolean work=minute>=480&&minute<600||minute>=630&&minute<720||minute>=810&&minute<900||minute>=930&&minute<1080;
            assert deadline(p,now,z,r,0)==(work?now+300000:0);
        }
        assert deadline(p,Shift.at(day.plusDays(30),510,z),z,r,0)==0;
        start(p,"Насос",t(8,0));start(p,"Клапан",t(8,3));
        p.jobs.get(0).setManual(true,t(8,5),false);
        assert deadline(p,t(8,5),z,r,0)==0;
        p.jobs.get(1).setManual(true,t(8,6),false);
        long due=deadline(p,t(8,6),z,r,0);
        assert due==t(8,11)&&deadline(p,t(8,10),z,r,due)==due&&deadline(p,t(8,12),z,r,due)==due;
        start(p,DEFAULT,due);
        assert deadline(p,t(9,0),z,r,0)==0&&!mustClose(p,due,t(9,0));
        assert mustClose(p,due,t(10,0))&&close(p,due,t(10,45));
        assert p.jobs.get(0).end==t(10,0);
        assert deadline(p,t(10,30),z,r,due)==t(10,35);
        start(p,"Отдыхаю",t(10,31));
        assert close(p,t(10,31),t(10,33));
        p.jobs.get(3).setManual(false,t(10,33),false);
        assert p.activeCount(t(10,34))==1;
        System.out.println("OK: idle deadline, 1440 minutes, paused jobs, rest and resumption");
    }
}
