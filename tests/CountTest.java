package ru.brigada.work;
import java.util.*;
import java.time.*;
import static ru.brigada.work.Wire.*;
class CountTest {
    public static void main(String[] args){
        assert VoiceTitle.pick(null).isEmpty();
        assert VoiceTitle.pick(Arrays.asList("",null,"  Ремонт  насоса\nГРП  ")).equals("Ремонт насоса ГРП");
        assert VoiceTitle.pick(Arrays.asList("я".repeat(159)+"🔧")).length()==159;
        Person p=new Person("1","Тест",1,1);
        ZoneId z=ZoneId.of("Asia/Yekaterinburg");LocalDate d=Rotation.FIRST;
        long start=Shift.at(d,480,z),coffee=Shift.at(d,600,z);
        assert p.activeCount(start)==0;
        for(int i=0;i<3;i++){
            p.start("Насос",start);Job j=p.jobs.get(0);j.zone=z.getId();j.setRotation(new Rotation(d.toEpochDay(),30,30),start);
        }
        assert p.activeCount(start)==3;
        p.jobs.get(0).setManual(true,start+500,false);
        assert p.activeCount(start+1000)==2;
        assert p.activeCount(coffee)==0;
        p.jobs.get(1).resumeCoffee(coffee+500);
        assert p.activeCount(coffee+1000)==1;
        assert p.activeCount(Shift.at(d,630,z))==2;
        p.finish(2,Shift.at(d,650,z));assert p.activeCount(Shift.at(d,660,z))==1;
        assert p.activeCount(Shift.at(d,720,z))==0;
        assert p.activeCount(Shift.at(d,1080,z))==0;
        assert p.activeCount(Shift.at(d.plusDays(30),480,z))==0;
        System.out.println("OK: count 0/3/2/0/1/2/1, lunch, night, rest, speech results");
    }
}
