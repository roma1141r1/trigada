package ru.brigada.work;
import java.util.*;
import java.net.*;
import java.util.concurrent.*;
import static ru.brigada.work.Wire.*;
class Test {
    static String code=code();
    static Book create(String id,String name){
        Book b=new Book();b.put(id,new Person(id,name,1,1));return b;
    }
    static Book run(Socket s,boolean c,Book b)throws Exception{
        try(Socket sock=s){
            s.setSoTimeout(3000);
            return new Link(s.getInputStream(),s.getOutputStream(),code).sync(b,c);
        }
    }
    static void pair(Book a,Book b)throws Exception{
        try(ServerSocket srv=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){
            FutureTask<Book> task=new FutureTask<>(()->run(srv.accept(),false,b));
            new Thread(task).start();
            Book x=run(new Socket(srv.getInetAddress(),srv.getLocalPort()),true,a);
            Book y=task.get();
            a.merge(x,a.keySet().iterator().next());b.merge(y,b.keySet().iterator().next());
        }
    }
    public static void main(String[] args)throws Exception{
        Job timer=new Job("Ремонт",1000,0);assert timer.elapsed(1000).equals("00:00:00");assert timer.elapsed(1000+90061000).equals("25:01:01");timer.end=1000+14402000;assert timer.elapsed(99999999).equals("04:00:02");
        String a=UUID.randomUUID().toString(),b=UUID.randomUUID().toString(),c=UUID.randomUUID().toString();
        Book A=create(a,"Роман"),B=create(b,"Иван"),C=create(c,"Сергей");
        A.get(a).start("Ремонт насоса ГРП",2);B.get(b).start("Датчик",10);
        pair(A,B);assert A.get(b).active().begin==10&&B.get(a).active().begin==2;
        pair(B,C);assert C.get(a).active().title.equals("Ремонт насоса ГРП");
        A.get(a).finish(1,12);C.get(c).start("Двигатель",1);
        pair(C,A);pair(B,C);pair(A,B);
        assert B.get(a).active()==null&&B.get(a).jobs.get(0).end==12;
        assert A.get(c).active()!=null&&A.get(b).jobs.size()==1;
        for(int i=0;i<1000;i++){A.get(a).start("Насос",22);A.get(a).finish(i+2,23);}
        pair(A,C);pair(A,C);assert C.get(a).jobs.size()==1001;
        Person me=A.get(a);
        me.start("Насос",1000);me.start("Клапан",2000);me.start("Насос",3000);
        assert me.running()==3;
        pair(A,B);pair(B,C);
        assert C.get(a).running()==3;
        me.finish(1003,5000);
        A=unpack(A.pack());me=A.get(a);
        assert me.running()==2&&me.jobs.get(1).elapsed(8000).equals("00:00:03");
        assert me.jobs.get(0).elapsed(8000).equals("00:00:05");
        assert me.jobs.get(2).elapsed(8000).equals("00:00:07");
        try{me.finish(1003,6000);throw new AssertionError();}catch(IllegalStateException expected){}
        me.finish(1004,9000);
        pair(A,C);pair(C,B);
        assert B.get(a).running()==1&&B.get(a).active().begin==1000;
        me.finish(1002,10000);pair(A,B);
        assert B.get(a).active()==null;
        System.out.println("OK: simultaneous, same titles, arbitrary order, reload, relay");
        byte[] n=random(12),u=random(16),v=random(16),data=crypt(1,hash(code),n,u,v,A.pack());
        try{crypt(2,hash("wrong"),n,u,v,data);throw new AssertionError();}catch(javax.crypto.AEADBadTagException expected){}
        data[1]^=1;
        try{crypt(2,hash(code),n,u,v,data);throw new AssertionError();}catch(javax.crypto.AEADBadTagException expected){}
        System.out.println("OK: two-way, relay, stale, repeated, 1001 jobs, wrong key, tamper");
    }
}
