package ru.brigada.work;
import java.io.*;
import java.net.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Identity.*;

class MoveTest {
    static final String team="Смена 1";
    static Person make(KeyPair admin,KeyPair device,String login,String name)throws Exception{
        Member m=new Member(request(team,login,name,device.getPublic()));
        Person p=new Person(m.id,name,10,1);
        p.request=m.req;p.cert=open(approve(m,admin,code()),m,device.getPrivate())[1];
        return p;
    }
    static void channel(Book b,KeyPair admin,KeyPair phone,String slot,boolean allow)throws Exception{
        String group=code();
        String[] compare=new String[2];boolean[] sent={false};
        Book[] installed={null};
        try(ServerSocket server=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){
            FutureTask<Void> task=new FutureTask<>(()->{
                try(Socket s=server.accept()){
                    s.setSoTimeout(5000);
                    Join.host(s.getInputStream(),s.getOutputStream(),admin,b.get(slot),
                        text->{compare[0]=text;return allow;},new Join.Host(){
                            public String authorize(Member m)throws Exception{
                                sent[0]=true;return approve(m,admin,group);
                            }
                            public Book snapshot(){return b;}
                            public void received(Book ack){b.merge(ack,"");}
                        });
                }catch(IOException e){if(allow)throw e;}
                return null;
            });
            new Thread(task).start();
            try(Socket s=new Socket(server.getInetAddress(),server.getLocalPort())){
                s.setSoTimeout(5000);
                Join.client(s.getInputStream(),s.getOutputStream(),phone,text->{compare[1]=text;return true;},(received,m,t)->{
                    assert open(t,m,phone.getPrivate())[2].equals(group);
                    installed[0]=received;
                });
            }catch(IOException e){if(allow)throw e;}
            task.get(7,TimeUnit.SECONDS);
        }
        assert sent[0]==allow&&compare[0].equals(compare[1]);
        if(allow){
            assert Arrays.equals(b.pack(),installed[0].pack());
            assert new Member(b.get(slot).request).pub.equals(enc(phone.getPublic().getEncoded()));
        }else assert installed[0]==null;
    }
    public static void main(String[] args)throws Exception{
        KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);
        KeyPair oldAdmin=g.generateKeyPair(),oldWorker=g.generateKeyPair(),admin=g.generateKeyPair(),phone=g.generateKeyPair();
        Book old=new Book();
        Person a=make(oldAdmin,oldAdmin,"roman","Роман"),v=make(oldAdmin,oldWorker,"vitaliy","Виталий");
        old.put(v.id,v);old.put(a.id,a);
        long t=Shift.at(Rotation.FIRST,540,ZoneId.of("UTC"));
        a.start("Диагностика",t);Job j=a.active();j.zone="UTC";j.setRotation(new Rotation(Rotation.FIRST.toEpochDay(),0,0),t);
        j.crew.put(v.id,v.name);
        v.start("Насос",t);v.finish(1,t+5000);
        Shared.control(old,v.id,a.id,1,t,Shared.PAUSE,t+7000,null);
        a.signature=sign(oldAdmin.getPrivate(),"record:",Identity.record(a));
        v.signature=sign(oldWorker.getPrivate(),"record:",Identity.record(v));
        byte[] before=old.pack();
        assert Arrays.equals(before,Legacy.decodeJournal(Legacy.read(new ByteArrayInputStream(before))).pack());
        AuthTest.reject(()->Legacy.decodeJournal(new byte[0]));
        AuthTest.reject(()->Legacy.decodeJournal(Arrays.copyOf(before,before.length-1)));
        AuthTest.reject(()->Legacy.read(new ByteArrayInputStream(new byte[Migration.MAX+1])));
        assert Migration.inspect(old).id.equals(a.id);
        Book damaged=unpack(before);damaged.get(a.id).active().title="Другая";
        AuthTest.reject(()->Migration.convert(damaged,admin));
        Book b=Migration.convert(old,admin);
        assert Arrays.equals(before,old.pack());
        assert b.size()==2&&b.get(v.id).jobs.get(0).end==t+5000;
        for(Person p:b.values())validate(p,admin.getPublic(),team);
        assert Shared.view(b).get(a.id).active().manualSince==t+7000;
        channel(b,admin,phone,v.id,false);
        channel(b,admin,phone,v.id,true);
        assert b.size()==2&&Shared.involved(Shared.view(b),v.id).jobs.size()==1;
        Shared.control(b,v.id,a.id,1,t,Shared.RESUME,t+9900,null);
        assert Shared.view(b).get(a.id).active().counted(t+10900)==8000;
        System.out.println("OK: 0.25 profiles, preserved IDs, immutable original, declined and accepted transfer, shared pause/resume");
    }
}
