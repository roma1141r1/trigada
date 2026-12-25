package ru.brigada.work;
import android.content.*;
import android.security.keystore.*;
import java.security.*;
import java.util.*;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.*;

final class Accounts {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("accounts2",0);}
    static KeyPair device()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        String alias="brigada.personal.v2";
        if(ks.containsAlias(alias))return new KeyPair(ks.getCertificate(alias).getPublicKey(),(PrivateKey)ks.getKey(alias,null));
        KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
        gen.initialize(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(2048).setDigests("SHA-256","SHA-1").setSignaturePaddings("PKCS1")
            .setEncryptionPaddings("OAEPPadding").build());
        return gen.generateKeyPair();
    }
    static void create(Context c,String team,String login,String name,String pass,String password)throws Exception{
        SharedPreferences p=prefs(c);check(!p.contains("req"));
        KeyPair pair=device();
        Member me=new Member(request(team,login,name,pair.getPublic()));
        SharedPreferences.Editor e=p.edit().putString("req",me.req).putString("personal",verifier(pass));
        if(password!=null){
            String token=approve(me,pair,code());
            open(token,me,pair.getPrivate());
            e.putString(AdminAccess.BOX,AdminAccess.seal(password,me.req)).putString("token",token).putString("admin",verifier(password)).putString("user:"+login,me.req);
        }
        check(e.commit());
    }
    static synchronized String issue(Context c,Member m,String password)throws Exception{
        SharedPreferences p=prefs(c);
        check(matches(password,p.getString("admin","")));
        check(m.team.equals(Store.me.team));
        check(m.req.equals(request(m.team,m.login,m.name,m.publicKey)));
        for(Person existing:Store.book.values()){
            if(existing.request.equals(m.req))continue;
            Member registered=new Member(existing.request);
            check(!existing.id.equals(m.id)&&!registered.login.equals(m.login)&&!existing.name.equalsIgnoreCase(m.name)&&!registered.pub.equals(m.pub));
        }
        for(Map.Entry<String,?> entry:p.getAll().entrySet()){
            if(!entry.getKey().startsWith("user:"))continue;
            Member old=new Member((String)entry.getValue());
            if(old.req.equals(m.req))continue;
            if(old.login.equals(m.login)||old.name.equalsIgnoreCase(m.name)||old.id.equals(m.id))
                throw new IllegalArgumentException(Lang.t("Логин, ФИО или телефон уже заняты"));
        }
        KeyPair pair=device();check(enc(pair.getPublic().getEncoded()).equals(Store.rootText));
        String token=approve(m,pair,Store.group);
        check(p.edit().putString("user:"+m.login,m.req).commit());
        return token;
    }
}
