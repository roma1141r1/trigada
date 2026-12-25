package ru.brigada.work;
import android.content.*;
import android.util.AtomicFile;
import java.io.*;
import java.security.*;
import java.util.*;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.*;

final class MoveStore {
    static void migrate(Context c,Book old,String pass,String teamPass)throws Exception{
        Member oldBoss=Migration.inspect(old);
        KeyPair pair=Accounts.device();
        Book b=Migration.convert(old,pair);
        Member me=new Member(b.get(oldBoss.id).request);
        String token=approve(me,pair,code());
        requireOwner(me,pair,token);
        install(c,b,me,token,verifier(pass),teamPass);
    }
    static void install(Context c,Book b,Member me,String token,String personal,String teamPass)throws Exception{
        synchronized(Accounts.class){
            SharedPreferences prefs=Accounts.prefs(c);check(!prefs.contains("req"));
            byte[] raw=b.pack();check(raw.length<=Migration.MAX);
            SharedPreferences.Editor e=prefs.edit().putString("req",me.req).putString("personal",personal)
                .putString("token",token).putBoolean("moved27",true);
            if(teamPass!=null){
                e.putString(AdminAccess.BOX,AdminAccess.seal(teamPass,me.req)).putString("admin",verifier(teamPass))
                    .putString("user:"+me.login,me.req);
            }
            Person local=Shared.view(b).get(me.id);
            for(Job j:local.jobs)if(j.rotation!=null){
                Rotation r=j.rotation;
                e.putBoolean("rotation17",true).putLong("anchor",r.anchor).putInt("onDays",r.work).putInt("offDays",r.rest);
                break;
            }
            AtomicFile file=new AtomicFile(new File(c.getFilesDir(),"journal2"));
            FileOutputStream out=file.startWrite();
            try{out.write(raw);file.finishWrite(out);}catch(IOException ex){file.failWrite(out);throw ex;}
            check(Arrays.equals(raw,file.readFully()));
            check(e.commit());
        }
    }
    static boolean slot(Person p)throws Exception{
        return !p.id.equals(Store.id)&&new Member(p.request).pub.equals(Store.rootText);
    }
    static String reserve(Member m)throws Exception{
        synchronized(Accounts.class){
            check(Store.pref.contains("admin")&&Store.me.pub.equals(Store.rootText));
            Person p=Store.book.get(m.id);
            check(p!=null&&slot(p)&&Migration.bind(p,m.publicKey).req.equals(m.req));
            check(!m.pub.equals(Store.rootText));
            for(Map.Entry<String,?> e:Store.pref.getAll().entrySet()){
                if(!e.getKey().startsWith("user:"))continue;
                Member old=new Member((String)e.getValue());
                if(old.req.equals(m.req))continue;
                check(!old.pub.equals(m.pub)&&!old.id.equals(m.id)&&!old.login.equals(m.login));
            }
            String token=approve(m,Accounts.device(),Store.group);
            check(Store.pref.edit().putString("user:"+m.login,m.req).commit());
            return token;
        }
    }
}
