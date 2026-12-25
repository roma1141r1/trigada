package ru.brigada.work;
import java.security.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Identity.*;
class AuthTest {
    interface Trial{void run()throws Exception;}
    static void reject(Trial action){try{action.run();throw new AssertionError();}catch(Exception expected){}}
    public static void main(String[] args)throws Exception{
        KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA");gen.initialize(2048);
        KeyPair root=gen.generateKeyPair(),worker=gen.generateKeyPair(),other=gen.generateKeyPair();
        String team="Смена 1";
        Member m=new Member(request(team,"ivan","Иван Иванов",worker.getPublic()));
        String secret=code(),token=approve(m,root,secret);
        String[] info=open(token,m,worker.getPrivate());assert info[2].equals(secret);
        reject(()->open(token,m,other.getPrivate()));
        reject(()->open(token,new Member(request(team,"roman","Роман",worker.getPublic())),worker.getPrivate()));
        Person p=new Person(m.id,m.name,1,123);
        p.request=m.req;p.cert=info[1];p.start("Насос",1000);
        p.signature=sign(worker.getPrivate(),"record:",record(p));
        Book b=new Book();b.put(p.id,p);
        validate(unpack(b.pack()).get(p.id),root.getPublic(),team);
        reject(()->validate(p,other.getPublic(),team));
        p.jobs.get(0).end=22;
        reject(()->validate(p,root.getPublic(),team));
        p.signature=sign(other.getPrivate(),"record:",record(p));
        reject(()->validate(p,root.getPublic(),team));
        String v=verifier("тестовый пароль");assert matches("тестовый пароль",v)&&!matches("иной пароль",v);
        Member boss=new Member(request(team,"roman","Роман",root.getPublic()));
        String ownerToken=approve(boss,root,secret);
        requireOwner(boss,root,ownerToken);
        reject(()->requireOwner(m,worker,token));
        reject(()->requireOwner(boss,other,ownerToken));
        javax.crypto.SecretKey k=new javax.crypto.spec.SecretKeySpec(random(32),"AES");
        String stored=protectTeam(k,"ТестовыйПароль",boss.req);
        assert revealTeam(k,stored,boss.req).equals("ТестовыйПароль");
        reject(()->revealTeam(k,stored,m.req));
        System.out.println("OK: owner only, device check, local team secret roundtrip");
        System.out.println("OK: password, enrollment, device binding, signatures, tamper");
    }
}
