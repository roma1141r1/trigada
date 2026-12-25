package ru.brigada.work;
import java.io.*;
import java.security.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Identity.*;
import javax.crypto.spec.SecretKeySpec;
class CloudTest {
 public static void main(String[] args)throws Exception{
    KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA");gen.initialize(2048);
    KeyPair root=gen.generateKeyPair();
    Person p=MoveTest.make(root,root,"roman","Роман");
    Book b=new Book();b.put(p.id,p);p.signature=sign(root.getPrivate(),"record:",record(p));
    Book old=unpack(b.pack());assert old.get(p.id).staff.isEmpty();
    p.staff="001234567";p.rev++;p.start("Выезд",1000);
    p.signature=sign(root.getPrivate(),"record:",record(p));
    String group=code(),pub=enc(root.getPublic().getEncoded());
    SecretKeySpec teamKey=new SecretKeySpec(random(32),"AES");
    String box=protectTeam(teamKey,"test-team",p.request);
    ByteArrayOutputStream buf=new ByteArrayOutputStream();
    new DataOutputStream(buf).writeUTF(box);buf.write(b.pack());
    byte[] sealed=CloudData.seal(buf.toByteArray(),group,pub);
    byte[] raw=CloudData.open(sealed,group,pub);
    DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw));
    assert revealTeam(teamKey,in.readUTF(),p.request).equals("test-team");
    Book cloud=unpack(in.readAllBytes());
    assert CloudData.merge(old,cloud,p.id,pub,root.getPublic(),MoveTest.team);
    assert old.get(p.id).staff.equals("001234567");
    assert !CloudData.merge(old,cloud,p.id,pub,root.getPublic(),MoveTest.team);
    AuthTest.reject(()->CloudData.open(sealed,code(),pub));
    sealed[45]^=1;AuthTest.reject(()->CloudData.open(sealed,group,pub));
    Link link=new Link(new ByteArrayInputStream(new byte[16]),new ByteArrayOutputStream(),code());
    ByteArrayOutputStream v=new ByteArrayOutputStream();DataOutputStream d=new DataOutputStream(v);
    d.writeUTF(Link.CREW);d.writeLong(5);
    assert link.delta(b,v.toByteArray()).isEmpty();
    assert link.delta(b,link.versions(new Book())).size()==1;
    p.staff="22";AuthTest.reject(()->validate(p,root.getPublic(),MoveTest.team));
    p.staff="1A";AuthTest.reject(()->b.pack());
    System.out.println("OK: Drive data, leading zeros, signed numbers, team box, merge, tamper, previous version");
 }
}
