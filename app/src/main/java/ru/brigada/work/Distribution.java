package ru.brigada.work;

import java.io.*;
import java.security.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Identity.*;

final class Distribution {
    static final String FEATURE="@trigada-apk-1";
    static final int LIMIT=32*1024*1024,CHUNK=16384;
    interface Progress {void update(int percent);}
    static byte[] manifest(long version,int length,byte[] digest,byte[] sender,byte[] receiver)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        DataOutputStream d=new DataOutputStream(b);
        d.writeLong(version);d.writeInt(length);d.write(digest);d.write(sender);d.write(receiver);
        return b.toByteArray();
    }
    static void offer(Link link,File apk,long version,PrivateKey admin)throws Exception{
        check(apk.isFile()&&apk.length()>0&&apk.length()<=LIMIT);
        int size=(int)apk.length();
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        byte[] buf=new byte[CHUNK];
        try(InputStream f=new FileInputStream(apk)){
            int n;while((n=f.read(buf))!=-1)md.update(buf,0,n);
        }
        byte[] hash=md.digest();
        String proof=sign(admin,"trigada-apk:",manifest(version,size,hash,link.mine,link.other));
        ByteArrayOutputStream header=new ByteArrayOutputStream();
        DataOutputStream d=new DataOutputStream(header);d.writeLong(version);d.writeInt(size);d.write(hash);d.writeUTF(proof);
        link.send(header.toByteArray());
        try(DataInputStream f=new DataInputStream(new BufferedInputStream(new FileInputStream(apk)))){
            for(int i=0;i<size;i+=CHUNK){
                byte[] data=read(f,Math.min(CHUNK,size-i));link.send(data);
            }
        }
        check(Arrays.equals(new byte[]{1},link.receive()));
    }
    static void receive(Link link,File target,long version,PublicKey admin,Progress progress)throws Exception{
        DataInputStream h=new DataInputStream(new ByteArrayInputStream(link.receive()));
        check(h.readLong()==version);int size=h.readInt();check(size>0&&size<=LIMIT);
        byte[] digest=read(h,32);String proof=h.readUTF();check(h.available()==0);
        verify(admin,"trigada-apk:",manifest(version,size,digest,link.other,link.mine),proof);
        MessageDigest md=MessageDigest.getInstance("SHA-256");progress.update(0);
        try(OutputStream f=new BufferedOutputStream(new FileOutputStream(target))){
            for(int i=0;i<size;){
                byte[] data=link.receive();check(data.length==Math.min(CHUNK,size-i));
                f.write(data);md.update(data);i+=data.length;
                progress.update((int)(100L*i/size));
            }
        }
        check(MessageDigest.isEqual(md.digest(),digest));
        link.send(new byte[]{1});
    }
}
