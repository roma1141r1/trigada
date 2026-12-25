package ru.brigada.work;
import java.io.*;
import java.util.*;
import java.security.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Identity.*;
class SharedTest {
    static Person person(Book b,String name){
        Person p=new Person(UUID.randomUUID().toString(),name,1,1);b.put(p.id,p);return p;
    }
    static Job job(Book b,Person p)throws Exception{return Shared.view(b).get(p.id).jobs.get(0);}
    public static void main(String[] args)throws Exception{
        Book b=new Book();
        Person a=person(b,"Роман"),c=person(b,"Иван"),d=person(b,"Олег");
        KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);
        KeyPair root=g.generateKeyPair(),key=g.generateKeyPair();
        Member m=new Member(request("Смена 1","ivan","Иван",key.getPublic()));
        b.remove(c.id);c.id=m.id;c.request=m.req;c.cert=open(approve(m,root,code()),m,key.getPrivate())[1];b.put(c.id,c);
        a.start("Насос",10);Job j=a.active();j.zone="UTC";j.setManual(true,20,false);j.crew.put(c.id,c.name);
        AuthTest.reject(()->Shared.edit(b,d.id,a.id,1,j,"Ошибка",j.crew,30));
        Book phone=unpack(b.pack());
        Shared.edit(phone,c.id,a.id,1,j,"Ремонт",j.crew,30);
        Person author=phone.get(c.id);author.signature=sign(key.getPrivate(),"record:",Identity.record(author));
        validate(unpack(phone.pack()).get(c.id),root.getPublic(),"Смена 1");
        assert job(phone,a).title.equals("Ремонт")&&phone.get(a.id).active().title.equals("Насос");
        Map<String,String> added=new LinkedHashMap<>(j.crew);added.put(d.id,d.name);
        Shared.edit(b,a.id,a.id,1,j,"Насос",added,30);
        Book both=unpack(b.pack());both.merge(unpack(phone.pack()),a.id);phone.merge(b,c.id);
        for(Book result:new Book[]{both,phone}){
            Job updated=job(result,a);
            assert updated.title.equals("Ремонт")&&updated.crew.equals(added)&&updated.manualSince==20;
        }
        Shared.edit(both,d.id,a.id,1,job(both,a),"Ремонт ГРП",added,15);
        assert job(both,a).title.equals("Ремонт ГРП");
        Shared.edit(both,a.id,a.id,1,job(both,a),"Ремонт ГРП",Collections.emptyMap(),50);
        AuthTest.reject(()->Shared.edit(both,c.id,a.id,1,j,"Запрещено",j.crew,60));
        both.get(c.id).edits.add(new Shared.Edit(c.id,a.id,1,10,60,"Нельзя"));
        assert job(both,a).title.equals("Ремонт ГРП");
        AuthTest.reject(()->validate(both.get(c.id),root.getPublic(),"Смена 1"));
        Link link=new Link(new ByteArrayInputStream(new byte[16]),new ByteArrayOutputStream(),code());
        ByteArrayOutputStream out=new ByteArrayOutputStream();DataOutputStream old=new DataOutputStream(out);
        old.writeUTF(Link.CREW);old.writeLong(2);
        assert link.delta(phone,out.toByteArray()).keySet().equals(Collections.singleton(d.id));
        assert link.delta(phone,link.versions(new Book())).size()==phone.size();
        Book x=unpack(phone.pack()),y=unpack(phone.pack());
        Shared.edit(x,c.id,a.id,1,job(x,a),"Первый вариант",added,51);
        Shared.edit(y,d.id,a.id,1,job(y,a),"Второй вариант",added,52);
        x.merge(y,c.id);y.merge(x,d.id);
        assert job(x,a).title.equals("Второй вариант")&&job(y,a).title.equals(job(x,a).title);
        phone.get(a.id).finish(1,70);
        Shared.edit(phone,c.id,a.id,1,job(phone,a),"Готово",added,80);
        assert job(phone,a).end==70&&job(phone,a).title.equals("Готово");
        System.out.println("OK: signed shared edits, offline merge, added and removed participants, permissions, archive");
    }
}
