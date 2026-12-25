package ru.brigada.work;
import java.io.*;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
class PlanTest {
    public static void main(String[] args)throws Exception{
        ZoneId z=ZoneId.of("Asia/Yekaterinburg");
        LocalDate day=LocalDate.of(2026,12,22);
        Rotation r=new Rotation(Rotation.FIRST.toEpochDay(),0,0);
        for(int minute:new int[]{600,900,1020}){
            Book b=new Book();
            Person p=SharedTest.person(b,"Роман"),q=SharedTest.person(b,"Виталий");
            long now=Shift.at(day,minute+14,z),end=Shift.at(day,minute+30,z);
            p.planCoffee("Прошивка Webasto",now,end,z,r,Collections.singletonMap(q.id,q.name));
            assert p.at==now;
            Book copy=unpack(b.pack());
            Job j=copy.get(p.id).active();
            assert j.title.equals("Прошивка Webasto")&&j.crew.containsKey(q.id);
            assert j.begin==end&&j.paused(end-1)&&j.counted(end-1)==0;
            assert !j.paused(end)&&j.counted(end+7000)==7000;
            assert new Timeline(copy.get(p.id),day,end+7000).busy==7000;
            for(Person person:copy.values()){
                Person mine=Shared.involved(copy,person.id);
                assert mine.activeCount(now)==0&&mine.activeCount(end)==1;
                assert IdleRules.afterCoffee(mine,end,z,r,end)==0;
            }
            AuthTest.reject(()->p.planCoffee("Проверка",end,end,z,r,Collections.emptyMap()));
            Shared.control(copy,q.id,p.id,1,end,Shared.FINISH,now+1000,null);
            assert Shared.view(unpack(copy.pack())).get(p.id).active()==null;
            p.start("Ремонт",now-1200000);
            Job old=p.active();old.zone=z.getId();old.setRotation(r,old.begin);
            old.assign(p.id,Collections.singletonMap(q.id,q.name));
            old.setManual(true,old.begin+7000,false);
            Shared.control(b,q.id,p.id,2,old.begin,Shared.PLAN,now,null);
            Job resumed=Shared.view(unpack(b.pack())).get(p.id).active();
            assert resumed.paused(end-1)&&!resumed.paused(end)&&resumed.counted(end+1000)==8000;
        }
        System.out.println("OK: all 3 coffee breaks, deferred start, shared resume, cancellation and planning exclusion");
    }
}
