package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
class ShiftTest {
    static ZoneId z=ZoneId.of("Asia/Yekaterinburg");
    static LocalDate day=LocalDate.of(2026,12,22);
    static long t(int h,int m){return Shift.at(day,h*60+m,z);}
    public static void main(String[] args)throws Exception{
        assert !Shift.validSession(-1,1000,3,3);
        assert Shift.validSession(10,3600009,3,3);
        assert !Shift.validSession(10,3600010,3,3);
        assert !Shift.validSession(10,400,3,4);
        Job j=new Job("Насос",t(7,0),0);j.zone=z.getId();
        assert j.elapsed(t(8,0)).equals("00:00:00");
        assert j.elapsed(t(10,15)).equals("02:00:00")&&j.paused(t(10,0))&&!j.paused(t(10,30));
        assert j.elapsed(t(13,29)).equals("03:30:00")&&j.paused(t(13,29))&&!j.paused(t(13,30));
        assert j.elapsed(t(13,31)).equals("03:31:00");
        assert j.elapsed(t(18,0)).equals("07:00:00")&&j.paused(t(18,0));
        assert j.elapsed(t(9,0)+86400000).equals("08:00:00");
        Job k=new Job("Клапан",t(10,4),0);k.zone=z.getId();
        k.resumeCoffee(t(10,4));assert k.elapsed(t(10,15)).equals("00:11:00");
        assert j.paused(t(10,15))&&!k.paused(t(10,15));
        assert k.paused(t(15,0));k.resumeCoffee(t(15,20));
        assert k.elapsed(t(15,30)).equals("03:36:00");
        k.end=t(15,32);assert k.elapsed(t(20,0)).equals("03:38:00");
        Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);p.jobs.add(k);p.jobs.add(j);
        p.jobs.add(new Job("Архив",t(7,0),t(19,0)));
        Book b=new Book();b.put(p.id,p);
        Book copy=unpack(b.pack());assert Arrays.equals(copy.pack(),b.pack());
        assert copy.get(p.id).jobs.get(2).elapsed(t(20,0)).equals("12:00:00");
        for(int i=0;i<8;i++)for(int lead:new int[]{1,5}){
            long when=Shift.next(t(0,0),i,lead,z);
            assert when==t(0,Shift.events[i]-lead);
            assert Shift.next(when,i,lead,z)==when+86400000L;
        }
        for(int m=0;m<1440;m++)assert Shift.exchangeTime(t(0,m),z)==(m>=480&&m<1080);
        assert Shift.next(t(7,59),0,0,z)==t(8,0)&&Shift.next(t(17,59),7,0,z)==t(18,0);
        j.setManual(true,t(11,30),false);
        assert j.elapsed(t(14,0)).equals("03:00:00")&&j.paused(t(14,0));
        Book restored=unpack(b.pack());Job saved=restored.get(p.id).jobs.get(1);
        assert saved.paused(t(14,0))&&saved.elapsed(t(14,0)).equals("03:00:00");
        saved.setManual(false,t(14,0),false);
        assert saved.elapsed(t(14,15)).equals("03:15:00");
        saved.setManual(true,t(14,30),false);
        try{saved.setManual(false,t(15,5),false);throw new AssertionError();}catch(IllegalStateException expected){}
        saved.setManual(false,t(15,5),true);saved.setManual(true,t(15,15),false);
        assert saved.elapsed(t(17,0)).equals("03:40:00");
        saved.setManual(false,t(15,20),true);
        assert saved.elapsed(t(15,50)).equals("04:10:00");
        saved.setManual(true,t(16,0),false);
        assert saved.elapsed(t(9,0)+86400000).equals("04:20:00");
        saved.end=t(9,0)+86400000;
        assert unpack(restored.pack()).get(p.id).jobs.get(1).elapsed(t(17,0)+86400000).equals("04:20:00");
        System.out.println("OK: exchange schedule 1440 minutes, manual pauses, reload, coffee, closed while paused");
        System.out.println("OK: timeout, pauses, lunch, overnight, overrides, archive, 16 alarms");
    }
}
