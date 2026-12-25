package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
class CoffeeTest{
    public static void main(String[] args){
        ZoneId z=ZoneId.of("Asia/Yekaterinburg");
        LocalDate d=LocalDate.of(2026,12,22);
        Rotation r=new Rotation(Rotation.FIRST.toEpochDay(),0,0);
        for(int m:new int[]{600,900,1020}){
            long a=Shift.at(d,m,z),b=a+1800000;
            assert Shift.countdown(a-1,z).isEmpty();
            assert Shift.countdown(a,z).equals("Кофе-тайм   30:00");
            assert Shift.countdown(b-1,z).endsWith("00:01");
            assert Shift.countdown(b,z).isEmpty();
            assert !Shift.night(Shift.phase(a,z))&&Shift.exchangeTime(a,z);
            Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);
            long marker=a-900000;
            p.start(IdleRules.DEFAULT,marker);
            Job plan=p.active();plan.zone=z.getId();plan.setRotation(r,marker);
            assert IdleRules.mustClose(p,marker,a);
            assert IdleRules.close(p,marker,a+4000)&&plan.end==a;
            assert IdleRules.deadline(p,a,z,r,0)==0;
            assert IdleRules.afterCoffee(p,b-1,z,r,b)==0;
            assert IdleRules.afterCoffee(p,b+4200,z,r,b)==b;
            p.start("Насос",a-60000);
            Job j=p.active();j.zone=z.getId();j.setRotation(r,j.begin);
            assert j.paused(a)&&!j.paused(b)&&j.counted(b)==60000;
            assert IdleRules.afterCoffee(p,b,z,r,b)==0;
            j.resumeCoffee(a+300000);
            assert j.counted(b)==26*60000;
            j.setManual(true,b-1000,false);
            assert IdleRules.afterCoffee(p,b,z,r,b)==b;
            assert IdleRules.afterCoffee(p,b+86400000,z,r,b)==0;
        }
        for(int event=5;event<=6;event++)for(int lead:new int[]{5,1})
            assert r.next(Shift.at(d,480,z),event,lead,z)==Shift.at(d,(event==5?1020:1050)-lead,z);
        assert Shift.night(Shift.phase(Shift.at(d,1080,z),z));
        assert Shift.countdown(Shift.at(d.minusDays(1),1030,z),z).isEmpty();
        assert Shift.countdown(Shift.at(d,750,z),z).isEmpty();
        System.out.println("OK: all three countdowns, planning closes/restarts, active jobs, reminders, history");
    }
}
