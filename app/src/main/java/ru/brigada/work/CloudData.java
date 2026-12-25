package ru.brigada.work;

import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import static ru.brigada.work.Wire.*;

final class CloudData {
    static final int LIMIT=8400000;
    static final byte[] magic={84,82,73,71,65,68,65,1};
    static Cipher cipher(int mode,String group,String root,byte[] nonce)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode,new SecretKeySpec(hash("Trigada Drive v1/"+group),"AES"),new GCMParameterSpec(128,nonce));
        c.updateAAD(magic);c.updateAAD(hash(root));return c;
    }
    static byte[] seal(byte[] raw,String group,String root)throws Exception{
        check(raw.length<LIMIT);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] nonce=random(12);out.write(magic);out.write(nonce);
        out.write(cipher(Cipher.ENCRYPT_MODE,group,root,nonce).doFinal(raw));return out.toByteArray();
    }
    static byte[] open(byte[] data,String group,String root)throws Exception{
        check(data.length>36&&data.length<LIMIT+36&&Arrays.equals(magic,Arrays.copyOf(data,8)));
        return cipher(Cipher.DECRYPT_MODE,group,root,Arrays.copyOfRange(data,8,20)).doFinal(data,20,data.length-20);
    }
    static boolean merge(Book local,Book other,String id,String pub,PublicKey root,String team)throws Exception{
        for(Person p:other.values()){
            Identity.validate(p,root,team);
            if(p.id.equals(id)&&p.rev>local.get(id).rev)check(new Identity.Member(p.request).pub.equals(pub));
        }
        boolean changed=false;
        for(Person p:other.values()){
            Person old=local.get(p.id);
            if(old==null||old.rev<p.rev){local.put(p.id,p);changed=true;}
        }
        return changed;
    }
    static byte[] read(InputStream stream)throws IOException{
        if(stream==null)throw new IOException();
        try(InputStream in=stream){
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            byte[] block=new byte[16384];int n;
            while((n=in.read(block))!=-1){check(b.size()+n<LIMIT+36);b.write(block,0,n);}
            return b.toByteArray();
        }
    }
}
