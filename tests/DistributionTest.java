package ru.brigada.work;
import java.io.*;
import java.net.*;
import java.util.*;
import java.security.*;
import java.nio.file.*;
import java.util.concurrent.*;
import static ru.brigada.work.Wire.*;
class DistributionTest {
    static KeyPair admin;
    static String secret=code();
    static File apk=new File(System.getProperty("test.apk","Trigada-0.30.apk"));
    static void run(Socket s,boolean client,boolean sender,File target,boolean invalid)throws Exception{
        try(Socket sock=s){
            sock.setSoTimeout(5000);sock.setTcpNoDelay(true);
            Link l=new Link(sock.getInputStream(),sock.getOutputStream(),secret);
            l.localVersion=sender?27:-26;
            Person p=new Person(UUID.randomUUID().toString(),sender?"Админ":"Иван",1,1);
            p.start("Ремонт",1);Book b=new Book();b.put(p.id,p);
            Book got=l.sync(b,client);
            assert got.size()==1&&!got.containsKey(p.id)&&l.peerVersion==(sender?-26:27);
            if(sender)Distribution.offer(l,apk,27,admin.getPrivate());
            else {
                int[] latest={-1};
                Distribution.receive(l,target,invalid?28:27,admin.getPublic(),n->{assert n>=latest[0];latest[0]=n;});
                assert latest[0]==100;
            }
        }
    }
    static void pair(boolean clientAdmin,boolean invalid)throws Exception{
        File f=File.createTempFile("bluetooth-test-",".apk");
        try(ServerSocket server=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){
            FutureTask<Void> other=new FutureTask<>(()->{run(server.accept(),false,!clientAdmin,f,invalid);return null;});
            new Thread(other).start();
            try{
                run(new Socket(server.getInetAddress(),server.getLocalPort()),true,clientAdmin,f,invalid);
                other.get(7,TimeUnit.SECONDS);assert !invalid;
                assert Arrays.equals(Files.readAllBytes(f.toPath()),Files.readAllBytes(apk.toPath()));
            }catch(IOException|ExecutionException e){if(!invalid)throw e;assert f.length()==0;}
        }finally{f.delete();}
    }
    public static void main(String[] args)throws Exception{
        KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);admin=g.generateKeyPair();
        pair(true,false);pair(false,false);pair(false,true);
        byte[] data=Distribution.manifest(27,5,random(32),random(16),random(16));
        String sig=Identity.sign(admin.getPrivate(),"trigada-apk:",data);
        try{Identity.verify(g.generateKeyPair().getPublic(),"trigada-apk:",data,sig);throw new AssertionError();}catch(IOException expected){}
        System.out.println("OK: APK bytes, journal first, both directions, version mismatch and wrong administrator rejected");
    }
}
