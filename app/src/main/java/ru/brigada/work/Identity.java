package ru.brigada.work;
import java.io.*;
import java.util.*;
import java.security.*;
import java.security.spec.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ru.brigada.work.Wire.*;

final class Identity {
    static byte[] loginBinding(String req,String verifier){
        return hash("Trigada/Login/1:"+req+":"+verifier);
    }
    static String enc(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    static byte[] dec(String s){return Base64.getUrlDecoder().decode(s);}
    static String derive(String pass,String salt)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),dec(salt),600000,256);
        try{return enc(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());}
        finally{spec.clearPassword();}
    }
    static String verifier(String pass)throws Exception{
        String salt=enc(random(16));return salt+"."+derive(pass,salt);
    }
    static boolean matches(String pass,String stored)throws Exception{
        int i=stored.indexOf('.');
        return i>0&&MessageDigest.isEqual(dec(stored.substring(i+1)),dec(derive(pass,stored.substring(0,i))));
    }
    static PublicKey key(String s)throws Exception{
        PublicKey k=KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(dec(s)));
        check(((java.security.interfaces.RSAPublicKey)k).getModulus().bitLength()==2048);
        check(enc(k.getEncoded()).equals(s));return k;
    }
    static String sign(PrivateKey k,String domain,byte[] data)throws Exception{
        Signature s=Signature.getInstance("SHA256withRSA");s.initSign(k);
        s.update(domain.getBytes(UTF_8));s.update(data);return enc(s.sign());
    }
    static void verify(PublicKey k,String domain,byte[] data,String sig)throws Exception{
        Signature s=Signature.getInstance("SHA256withRSA");s.initVerify(k);
        s.update(domain.getBytes(UTF_8));s.update(data);check(s.verify(dec(sig)));
    }
    static byte[] wrap(int mode,Key k,byte[] data)throws Exception{
        Cipher c=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        c.init(mode,k,new OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA1,PSource.PSpecified.DEFAULT));
        return c.doFinal(data);
    }
    static String request(String team,String login,String name,PublicKey k){
        return "B2."+enc(team.getBytes(UTF_8))+"."+login+"."+enc(name.getBytes(UTF_8))+"."+enc(k.getEncoded());
    }
    static final class Member {
        final String team,login,name,id,req,pub;
        final PublicKey publicKey;
        Member(String r)throws Exception{
            check(r.length()<1200);
            String[] a=r.split("[.]",-1);check(a.length==5||a.length==6);
            team=new String(dec(a[1]),UTF_8);login=a[2];name=new String(dec(a[3]),UTF_8);pub=a[4];
            check(login.matches("[a-z0-9_-]{2,32}")&&!login.contains("."));
            check(valid(team)&&valid(name));
            publicKey=key(pub);req=r;
            String raw=request(team,login,name,publicKey);
            if(a.length==6){
                id=UUID.fromString(a[5]).toString();
                check((raw+"."+id).equals(r));
            }else{
                check(raw.equals(r));id=UUID.nameUUIDFromBytes(hash(pub)).toString();
            }
        }
        boolean valid(String s){return s.length()<=40&&s.matches("[\\p{L}\\p{N} ._’'()–—-]+")&&!s.trim().isEmpty()&&s.trim().equals(s);}
    }
    static String approve(Member m,KeyPair admin,String secret)throws Exception{
        String cert=sign(admin.getPrivate(),"member:",m.req.getBytes(UTF_8));
        String payload="OK2."+enc(admin.getPublic().getEncoded())+"."+cert+"."+enc(wrap(1,m.publicKey,secret.getBytes(UTF_8)));
        return payload+"."+sign(admin.getPrivate(),"invite:",payload.getBytes(UTF_8));
    }
    static String[] open(String token,Member m,PrivateKey k)throws Exception{
        check(token.length()<2300);String[] a=token.split("[.]",-1);check(a.length==5&&a[0].equals("OK2"));
        PublicKey root=key(a[1]);
        verify(root,"invite:",token.substring(0,token.lastIndexOf('.')).getBytes(UTF_8),a[4]);
        verify(root,"member:",m.req.getBytes(UTF_8),a[2]);
        String secret=new String(wrap(2,k,dec(a[3])),UTF_8);
        check(secret.matches("[a-f0-9]{24}"));return new String[]{a[1],a[2],secret};
    }
    static void requireOwner(Member member,KeyPair device,String token)throws Exception{
        check(member.pub.equals(enc(device.getPublic().getEncoded())));
        String[] data=open(token,member,device.getPrivate());
        check(member.pub.equals(data[0]));
    }
    static String protectTeam(SecretKey key,String pass,String req)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key);c.updateAAD(req.getBytes(UTF_8));
        return enc(c.getIV())+"."+enc(c.doFinal(pass.getBytes(UTF_8)));
    }
    static String revealTeam(SecretKey key,String saved,String req)throws Exception{
        String[] box=saved.split("[.]");check(box.length==2);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,dec(box[0])));
        c.updateAAD(req.getBytes(UTF_8));
        return new String(c.doFinal(dec(box[1])),UTF_8);
    }
    static byte[] record(Person p)throws IOException{
        Book one=new Book();one.put(p.id,p);String saved=p.signature;
        try{p.signature="";return one.pack();}finally{p.signature=saved;}
    }
    static void validate(Person p,PublicKey root,String team)throws Exception{
        Member m=new Member(p.request);
        check(team.equals(m.team)&&p.id.equals(m.id)&&p.name.equals(m.name));
        verify(root,"member:",p.request.getBytes(UTF_8),p.cert);
        verify(m.publicKey,"record:",record(p),p.signature);
    }
}
