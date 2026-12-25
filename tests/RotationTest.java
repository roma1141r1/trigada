package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
class RotationTest {
    static ZoneId z=ZoneId.of("Asia/Yekaterinburg");
    static long t(String day,int h,int m){return Shift.at(LocalDate.parse(day),60*h+m,z);}
    public static void main(String[] args)throws Exception{
        Rotation r=new Rotation(Rotation.FIRST.toEpochDay(),30,30);
        LocalDate first=Rotation.FIRST;
        assert first.equals(LocalDate.of(2026,12,15));
        assert r.change(first).equals(LocalDate.of(2027,1,14));
        assert r.change(first.plusDays(30)).equals(LocalDate.of(2027,2,13));
        long last=t("2027-01-13",18,0),restart=t("2027-02-13",7,50);
        for(int i=-180;i<3650;i++){
            LocalDate day=first.plusDays(i);
            assert r.working(day)==(Math.floorMod(i,60)<30);
            assert r.clock(Shift.at(day,1080,z),z)-r.clock(Shift.at(day,480,z),z)==(r.working(day)?(day.isBefore(Shift.THIRD)?27000000:25200000):0);
        }
        for(int d=30;d<60;d++){
            for(int minute=0;minute<1440;minute++){
                long at=Shift.at(first.plusDays(d),minute,z);
                assert !r.working(at,z)&&r.clock(at,z)==r.clock(last,z);
            }
        }
        for(int i=0;i<8;i++)for(int lead:new int[]{0,1,5}){
            long alarm=r.next(last,i,lead,z);
            assert alarm==Shift.at(LocalDate.of(2027,2,13),Shift.events[i]-lead,z)&&alarm>restart;
        }
        Job j=new Job("Насос",t("2027-01-13",16,0),0);
        j.zone=z.getId();j.setRotation(r,j.begin);
        assert j.elapsed(last).equals("01:30:00");
        assert j.elapsed(restart).equals("01:30:00");
        assert j.paused(t("2027-02-12",11,30));
        assert j.elapsed(t("2027-02-13",9,0)).equals("02:30:00");
        j.setManual(true,t("2027-01-13",17,0),false);
        j.setManual(false,t("2027-02-13",9,0),false);
        assert j.elapsed(t("2027-02-13",10,0)).equals("02:00:00");
        Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);
        p.jobs.add(j);Book b=new Book();b.put(p.id,p);
        Book copy=unpack(b.pack());assert Arrays.equals(copy.pack(),b.pack());
        assert copy.get(p.id).jobs.get(0).elapsed(t("2027-02-13",10,0)).equals("02:00:00");
        j.setRotation(new Rotation(first.toEpochDay(),15,15),t("2027-02-13",10,0));
        assert j.elapsed(t("2027-02-13",10,0)).equals("02:00:00");
        System.out.println("OK: 30/30, 43200 rest minutes, next alerts, signed payload format, manual pause, change of roster");
    }
}
