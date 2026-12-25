package ru.brigada.work;
import java.io.*;
import java.util.*;
import java.time.*;
import static ru.brigada.work.Wire.*;
class CrewTest {
    public static void main(String[] args)throws Exception{
        String id=UUID.randomUUID().toString();
        long t=Shift.at(Rotation.FIRST,540,ZoneId.of("UTC"));
        Person p=new Person(id,"Роман",1,t); Book b=new Book();b.put(id,p);
        p.start("Насос",t);Job j=p.active();j.zone="UTC";
        assert j.crew.isEmpty();
        j.setManual(true,t+60000,false);
        long rev=p.rev;
        Map<String,String> names=new LinkedHashMap<>();
        names.put(UUID.randomUUID().toString(),"Иван");
        names.put(UUID.randomUUID().toString(),"Пётр");
        p.editJob(1,t,"Ремонт насоса",names,t+120000);
        assert p.rev==rev+1&&j.counted(t+120000)==60000&&j.paused(t+120000);
        assert j.crew.equals(names)&&j.title.equals("Ремонт насоса");
        byte[] raw=b.pack();Book copy=unpack(raw);
        assert Arrays.equals(copy.pack(),raw);
        Job saved=copy.get(id).active();
        assert saved.crew.equals(names)&&saved.manualSince==t+60000&&saved.marks.size()==j.marks.size();
        Link link=new Link(new ByteArrayInputStream(new byte[16]),new ByteArrayOutputStream(),code());
        assert link.delta(b,new byte[0]).isEmpty();
        assert link.delta(b,link.versions(new Book())).size()==1;
        try{p.editJob(1,t," ",names,t+120000);throw new AssertionError();}catch(IOException ok){}
        j.setManual(false,t+180000,false);
        p.editJob(1,t,"Работа",names,t+200000);
        assert !j.paused(t+200000)&&j.counted(t+200000)==80000;
        p.finish(1,t+240000);
        p.editJob(1,t,"Готово",Collections.emptyMap(),t+300000);
        assert j.end==t+240000&&j.crew.isEmpty()&&link.delta(b,new byte[0]).size()==1;
        System.out.println("OK: crew, editing, pauses, archive, protocol compatibility");
    }
}
