package ru.brigada.work;
import java.io.*;
import java.security.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.*;

final class Migration {
    static final int MAX=8388400;
    static Member inspect(Book old)throws Exception{
        Member boss=null;
        Set<String> logins=new HashSet<>();
        for(Person p:old.values()){
            Member m=new Member(p.request);
            check(m.req.equals(request(m.team,m.login,m.name,m.publicKey))&&logins.add(m.login));
            if(boss==null)try{
                validate(p,m.publicKey,m.team);boss=m;
            }catch(GeneralSecurityException|IOException ignored){}
        }
        check(boss!=null);
        for(Person p:old.values())validate(p,boss.publicKey,boss.team);
        Shared.view(old);
        return boss;
    }
    static Member bind(Person p,PublicKey key)throws Exception{
        Member old=new Member(p.request);
        return new Member(request(old.team,old.login,p.name,key)+"."+p.id);
    }
    static void claim(Person p,Member m,String cert,PrivateKey device)throws Exception{
        check(p.id.equals(m.id)&&p.name.equals(m.name));
        p.request=m.req;p.cert=cert;p.rev++;
        p.signature=sign(device,"record:",record(p));
    }
    // Keep signed history and all job numbers stable. Unclaimed slots are held by the new administrator.
    static Book convert(Book old,KeyPair admin)throws Exception{
        inspect(old);
        Book b=unpack(old.pack());
        for(Person p:b.values()){
            Member member=bind(p,admin.getPublic());
            claim(p,member,sign(admin.getPrivate(),"member:",member.req.getBytes(UTF_8)),admin.getPrivate());
            validate(p,admin.getPublic(),member.team);
        }
        check(b.pack().length<=MAX);return b;
    }
    static void accept(Book b,Member m,String token,KeyPair device,String adminPub)throws Exception{
        String[] data=open(token,m,device.getPrivate());
        check(data[0].equals(adminPub)&&!adminPub.equals(m.pub)&&m.pub.equals(enc(device.getPublic().getEncoded())));
        PublicKey root=key(adminPub);
        for(Person p:b.values())validate(p,root,m.team);
        Person slot=b.get(m.id);check(slot!=null);
        Member before=new Member(slot.request);
        check(before.pub.equals(adminPub)&&bind(slot,device.getPublic()).req.equals(m.req));
        claim(slot,m,data[1],device.getPrivate());
        validate(slot,root,m.team);Shared.view(b);
    }
    static String compare(String admin,String worker,String nonce){
        String code=enc(hash("join27:"+admin+":"+worker+":"+nonce)).substring(0,12);
        return code.substring(0,4)+" "+code.substring(4,8)+" "+code.substring(8);
    }
}
