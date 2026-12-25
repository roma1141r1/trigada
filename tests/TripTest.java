package ru.brigada.work;
import java.util.*;
import static ru.brigada.work.Wire.*;
class TripTest{
    public static void main(String[] args)throws Exception{
        for(String good:new String[]{"007","42А","125/2","123-Б","4.1"})assert Trip.valid(good);
        for(String bad:new String[]{"","куст","-","1/","1 2","1//3","123456789012345678901"})assert !Trip.valid(bad);
        assert !Trip.isTrip("Ремонт насоса на кусте");
        assert Trip.title(" 007 ","").equals("Выезд на кустовую площадку №007");
        String title=Trip.title("125Б","Ремонт насоса");
        assert WorkIcon.icon(title).equals("🚙");
        Book b=new Book();Person p=SharedTest.person(b,"Роман"),q=SharedTest.person(b,"Виталий");
        p.start(title,10);p.active().assign(p.id,Collections.singletonMap(q.id,q.name));
        Book copy=unpack(b.pack());
        Job j=Shared.involved(copy,q.id).active();
        assert j.title.equals("Выезд на кустовую площадку №125Б · Ремонт насоса")&&Trip.isTrip(j.title);
        System.out.println("OK: trip number, title, icon, team, round trip");
    }
}
