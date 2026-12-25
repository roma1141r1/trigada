package ru.brigada.work;
import java.util.*;
import java.time.*;
import java.io.*;
import static ru.brigada.work.Wire.*;
class MonthTest {
 public static void main(String[] args)throws Exception{
    LocalDate a=Rotation.FIRST;
    ZoneId z=ZoneId.of("Asia/Yekaterinburg");
    Rotation r=Rotation.configured(a.toEpochDay(),30,30,false);
    assert r.monthly()&&!Rotation.configured(a.toEpochDay(),30,30,true).monthly();
    assert Rotation.configured(a.toEpochDay(),31,30,false).monthly();
    assert !Rotation.configured(a.toEpochDay(),15,15,false).monthly();
    assert r.describe(a.plusDays(7)).equals("Вахта 8 из 31 · по 14.01.2027\nДо конца вахты осталось 23 дня");
    assert r.describe(a.plusDays(6)).endsWith("осталось 24 дня");
    assert r.describe(a.plusDays(9)).endsWith("остался 21 день");
    assert r.describe(a.plusDays(19)).endsWith("осталось 11 дней");
    assert r.describe(a.plusDays(29)).endsWith("остался 1 день");
    assert r.describe(a.plusDays(30)).endsWith("Сегодня последний день вахты");
    assert !r.describe(a.plusDays(31)).contains("До конца вахты");
    assert r.describe(a.plusMonths(2)).endsWith("осталось 27 дней");
    assert new Rotation(a.toEpochDay(),15,15).describe(a).endsWith("осталось 14 дней");
    assert r.working(a.plusDays(30))&&!r.working(a.plusDays(31));
    assert r.change(a.plusDays(31)).equals(LocalDate.of(2027,2,15));
    assert r.next(Shift.at(a.plusDays(30),1080,z),0,5,z)==Shift.at(a.plusMonths(2),475,z);
    for(int month=1;month<=12;month++)for(int day:new int[]{1,15,28,29,30,31}){
        LocalDate start=LocalDate.of(2026,month,Math.min(day,YearMonth.of(2026,month).lengthOfMonth()));
        Rotation cycle=new Rotation(start.toEpochDay(),0,0);
        for(int n=-60;n<=90;n++){
            LocalDate left=start.plusMonths(n),right=start.plusMonths(n+1);
            assert cycle.change(left).equals(right);
            assert cycle.working(right.minusDays(1))==(n%2==0);
            long ms=cycle.clock(Shift.at(right,0,z),z)-cycle.clock(Shift.at(left,0,z),z);
            long expected=0;
            if(n%2==0)for(LocalDate date=left;date.isBefore(right);date=date.plusDays(1))expected+=date.isBefore(Shift.THIRD)?27000000L:25200000L;
            assert ms==expected;
        }
    }
    Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);
    long t=Shift.at(a,480,z);p.start("Ремонт",t);Job j=p.active();j.zone=z.getId();
    j.setRotation(new Rotation(a.toEpochDay(),30,30),t);
    long change=Shift.at(a.plusDays(7),990,z),before=j.counted(change);
    j.setRotation(r,change);assert j.counted(change)==before;
    assert j.counted(Shift.at(a.plusMonths(2),480,z))==7*27000000L+24*25200000L;
    Book b=new Book();b.put(p.id,p);assert Arrays.equals(b.pack(),unpack(b.pack()).pack());
    Link link=new Link(new ByteArrayInputStream(new byte[16]),new ByteArrayOutputStream(),code());
    ByteArrayOutputStream out=new ByteArrayOutputStream();DataOutputStream old=new DataOutputStream(out);
    old.writeUTF(Link.CREW);old.writeLong(1);
    assert link.delta(b,out.toByteArray()).isEmpty();
    assert link.delta(b,link.versions(new Book())).size()==1;
    System.out.println("OK: "+r.describe(a.plusDays(7))+", leap years, month ends, migration, protocol");
 }
}
