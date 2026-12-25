package ru.brigada.work;
import java.io.*;
import java.security.KeyPair;
import java.util.Arrays;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.*;

final class Join {
    interface Confirm {boolean ok(String code)throws Exception;}
    interface Host {
        String authorize(Member member)throws Exception;
        Book snapshot()throws Exception;
        void received(Book ack)throws Exception;
    }
    interface Client {void install(Book b,Member m,String token)throws Exception;}
    static void host(InputStream in,OutputStream out,KeyPair pair,Person slot,Confirm confirm,Host host)throws Exception{
        DataInputStream input=new DataInputStream(in);DataOutputStream output=new DataOutputStream(out);
        String worker=input.readUTF(),admin=enc(pair.getPublic().getEncoded());
        check(!worker.equals(admin));
        Member m=Migration.bind(slot,key(worker));
        String secret=enc(random(32));
        output.writeUTF(admin);output.writeUTF(enc(wrap(1,m.publicKey,secret.getBytes(UTF_8))));output.flush();
        Link link=new Link(in,out,secret);
        check(Arrays.equals(link.receive(),new byte[]{1}));
        check(confirm.ok(Migration.compare(admin,worker,secret)));
        check(Arrays.equals(link.receive(),new byte[]{2}));
        String token=host.authorize(m);
        link.send((m.req+"\n"+token).getBytes(UTF_8));
        link.send(host.snapshot().pack());
        Book ack=unpack(link.receive());
        check(ack.size()==1&&ack.containsKey(m.id)&&ack.get(m.id).request.equals(m.req));
        validate(ack.get(m.id),pair.getPublic(),m.team);
        host.received(ack);
        link.send(new byte[]{3});
    }
    static void client(InputStream in,OutputStream out,KeyPair pair,Confirm confirm,Client client)throws Exception{
        DataInputStream input=new DataInputStream(in);DataOutputStream output=new DataOutputStream(out);
        String worker=enc(pair.getPublic().getEncoded());output.writeUTF(worker);output.flush();
        String admin=input.readUTF();key(admin);
        String secret=new String(wrap(2,pair.getPrivate(),dec(input.readUTF())),UTF_8);
        Link link=new Link(in,out,secret);
        link.send(new byte[]{1});
        check(confirm.ok(Migration.compare(admin,worker,secret)));
        link.send(new byte[]{2});
        String[] grant=new String(link.receive(),UTF_8).split("\n",-1);check(grant.length==2);
        Member m=new Member(grant[0]);
        Book b=unpack(link.receive());
        Migration.accept(b,m,grant[1],pair,admin);
        client.install(b,m,grant[1]);
        try{
            Book ack=new Book();ack.put(m.id,b.get(m.id));link.send(ack.pack());
            link.receive();
        }catch(IOException ignored){} // Normal journal exchange also relays the signed claim.
    }
}
