package ru.brigada.work;
import android.content.*;
import java.security.*;
import static ru.brigada.work.Identity.*;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import static ru.brigada.work.Wire.*;

final class Store {
    static volatile Book book;
    private static Book source;
    static AtomicFile file;
    static String id,group;
    static SharedPreferences pref;
    static volatile String status=Lang.t("Обмен выключен");
    static volatile long last;
    static volatile int change;
    static Member me;
    static String rootText;
    static PublicKey root;
    static PrivateKey device;
    static boolean enrolled(){return book!=null&&root!=null;}
    static synchronized void init(Context c)throws Exception{
        if(enrolled())return;
        pref=Accounts.prefs(c);
        me=new Member(pref.getString("req",""));id=me.id;
        device=Accounts.device().getPrivate();
        String[] data=Identity.open(pref.getString("token",""),me,device);
        rootText=data[0];root=key(rootText);group=data[2];
        last=pref.getLong("sync",0);
        file=new AtomicFile(new File(c.getFilesDir(),"journal2"));
        if(file.getBaseFile().exists()){
            Book loaded=unpack(file.readFully());
            check(loaded.containsKey(id));
            for(Person q:loaded.values())validate(q,root,me.team);
            if(upgrade(loaded.get(id),loaded))save(loaded);else {source=loaded;book=Shared.view(loaded);}return;
        }
        Person p=new Person(id,me.name,1,System.currentTimeMillis());
        p.request=me.req;p.cert=data[1];
        SharedPreferences prev=c.getSharedPreferences("settings",0);
        String old=prev.getString("group","");
        if(old.matches("[a-f0-9]{24}")){
            AtomicFile f=new AtomicFile(new File(c.getFilesDir(),"team_"+old));
            if(f.getBaseFile().exists()){
                Person prior=decode(f.readFully(),true).get(prev.getString("id",""));
                if(prior!=null)p.jobs.addAll(prior.jobs);
            }
        }
        upgrade(p,null);Book b=new Book();b.put(id,p);save(b);
    }
    static boolean upgrade(Person p,Book raw){
        boolean changed=false;
        for(Job j:p.jobs)if(j.end==0&&j.zone.isEmpty()){
            j.zone=java.time.ZoneId.systemDefault().getId();changed=true;
        }
        Rotation r=Roster.read(pref);
        for(Job j:p.jobs)if(j.end==0&&(j.rotation==null||r.monthly()&&!j.rotation.monthly())){
            if(raw!=null&&Shared.hasTimer(raw,p.id,p.jobs.size()-p.jobs.indexOf(j)))continue;
            j.setRotation(r,System.currentTimeMillis());changed=true;
        }
        if(changed)p.rev++;
        return changed;
    }
    static void save(Book b)throws IOException{
        Person p=b.get(id);
        try{p.signature=sign(device,"record:",record(p));}
        catch(Exception e){throw new IOException(e);}
        byte[] raw=b.pack();
        check(raw.length<8388500);
        Book display=Shared.view(b);
        FileOutputStream o=file.startWrite();
        try{o.write(raw);file.finishWrite(o);}
        catch(IOException e){file.failWrite(o);throw e;}
        source=b;book=display;change++;Duty.refresh();
    }
    static synchronized Book snapshot()throws IOException{return unpack(source.pack());}
    static synchronized void number(String value)throws IOException{
        check(value.matches("[0-9]{0,20}"));
        Book b=snapshot();Person p=b.get(id);
        if(value.equals(p.staff))return;
        p.staff=value;p.rev++;p.at=System.currentTimeMillis();save(b);
    }
    static synchronized byte[] cloud(Book incoming)throws Exception{
        Book b=snapshot();
        if(incoming!=null&&CloudData.merge(b,incoming,id,me.pub,root,me.team))save(b);
        return source.pack();
    }
    static synchronized void rotation(Rotation r)throws IOException{
        Book b=snapshot();Person p=b.get(id);long now=System.currentTimeMillis();
        long idle=pref.getLong("idleJob",0);
        boolean closeIdle=idle>0&&(r.hours.start!=Hours.local.start||r.hours.end!=Hours.local.end)
            &&IdleRules.close(p,idle,now);
        for(int i=0;i<p.jobs.size();i++){
            if(p.jobs.get(i).end!=0)continue;
            Job j=book.get(id).jobs.get(i);int n=p.jobs.size()-i;
            if(j.end!=0)continue;
            if(!j.crew.isEmpty()||Shared.hasTimer(b,id,n))Shared.control(b,id,id,n,j.begin,Shared.ROSTER,now,r);
            else p.jobs.get(i).setRotation(r,now);
        }
        p.rev++;p.at=now;save(b);
        if(closeIdle)pref.edit().remove("idleJob").apply();
        Hours.local=r.hours;
        pref.edit().putInt("dayStart",r.hours.start).putInt("dayEnd",r.hours.end).putBoolean("rotation17",true).putLong("anchor",r.anchor).putInt("onDays",r.work).putInt("offDays",r.rest).apply();
    }
    static void requireWork()throws IOException{check(Roster.read(pref).working(java.time.LocalDate.now()));}
    static synchronized void startIdle(String title,long now)throws IOException{
        Book b=snapshot();Person p=b.get(id);
        java.time.ZoneId zone=java.time.ZoneId.systemDefault();
        Rotation r=Roster.read(pref);
        check(IdleRules.until(now,zone,r)>0&&Shared.involved(book,id).activeCount(now)==0);
        p.start(title,now);Job j=p.jobs.get(0);j.zone=zone.getId();j.setRotation(r,now);
        save(b);pref.edit().putLong("idleJob",now).remove("idleDeadline").apply();
    }
    static synchronized Map<String,String> colleagues(){
        Map<String,String> known=new LinkedHashMap<>();
        for(Person p:book.values())known.put(p.id,p.name);
        if(pref.contains("admin"))for(Map.Entry<String,?> e:pref.getAll().entrySet()){
            if(e.getKey().startsWith("user:"))try{
                Member m=new Member((String)e.getValue());known.put(m.id,m.name);
            }catch(Exception ignored){}
        }
        known.remove(id);return known;
    }
    static synchronized void editJob(String owner,int number,Job original,String title,Map<String,String> selected)throws IOException{
        requireWork();Book b=snapshot();
        Shared.edit(b,id,owner,number,original,title,selected,System.currentTimeMillis());save(b);
    }
    static synchronized void planCoffee(String title,long start,Map<String,String> selected)throws IOException{
        requireWork();Book b=snapshot();
        b.get(id).planCoffee(title,System.currentTimeMillis(),start,java.time.ZoneId.systemDefault(),Roster.read(pref),selected);
        save(b);
    }
    static synchronized long pastJob(String title,long start,long end,boolean subtract,java.time.ZoneId zone,Map<String,String> selected)throws IOException{
        Book b=snapshot();
        Job j=PastJob.add(b.get(id),title,start,end,System.currentTimeMillis(),subtract,zone,Roster.read(pref),selected);
        save(b);
        return j.carried;
    }
    static synchronized void startJob(String title,boolean coffee,boolean night,Map<String,String> selected)throws IOException{
        Book b=snapshot();Person p=b.get(id);
        long now=System.currentTimeMillis();
        requireWork();IdleRules.close(p,pref.getLong("idleJob",0),now);
        p.start(title,now);Job j=p.jobs.get(0);j.zone=java.time.ZoneId.systemDefault().getId();
        j.setRotation(Roster.read(pref),now);
        j.assign(id,selected);
        if(night)j.resumeNight(now);
        else if(Shift.coffee(Shift.phase(now,j.zoneId()))){
            check(coffee);j.resumeCoffee(now);
        }
        save(b);pref.edit().remove("idleJob").remove("idleDeadline").apply();
    }
    static synchronized void control(Shared.Entry entry,int action)throws IOException{
        requireWork();
        String owner=entry.owner.id;int n=entry.number;
        Person author=book.get(owner);check(author!=null&&n>0&&n<=author.jobs.size());
        Job j=author.jobs.get(author.jobs.size()-n);
        check(j.begin==entry.job.begin&&j.end==0&&Shared.canEdit(owner,j,id));
        long now=System.currentTimeMillis(),marker=pref.getLong("idleJob",0);
        Book b=snapshot();Person p=b.get(id);
        boolean mine=id.equals(owner),idle=mine&&j.begin==marker;
        boolean resume=action==Shared.RESUME||action==Shared.NIGHT||action==Shared.COFFEE;
        if(resume&&!idle)IdleRules.close(p,marker,now);
        if(mine&&j.crew.isEmpty()&&!Shared.hasTimer(b,id,n)){
            Job target=p.jobs.get(p.jobs.size()-n);
            if(action==Shared.FINISH)p.finish(n,now);
            else{
                if(action==Shared.PLAN)target.afterCoffee(now);
                else if(action==Shared.NIGHT)target.resumeNight(now);
                else target.setManual(action==Shared.PAUSE,now,action==Shared.COFFEE);
                p.rev++;p.at=now;
            }
        }else Shared.control(b,id,owner,n,j.begin,action,now,null);
        save(b);
        if(resume||idle)pref.edit().remove("idleJob").remove("idleDeadline").apply();
    }
    static synchronized Book forGroup(String g)throws IOException{check(g.equals(group));return snapshot();}
    static synchronized void heartbeat(String g)throws IOException{
        long t=System.currentTimeMillis();
        if(group.equals(g)&&Math.abs(t-book.get(id).at)>=60000){
            Book b=snapshot();Person p=b.get(id);p.at=t;p.rev++;save(b);
        }
    }
    static synchronized void accept(String g,Book updates)throws IOException{
        if(!group.equals(g))return;
        try{for(Person p:updates.values())validate(p,root,me.team);}catch(Exception e){throw new IOException(e);}
        if(!updates.isEmpty()){Book b=snapshot();b.merge(updates,id);save(b);}
        last=System.currentTimeMillis();pref.edit().putLong("sync",last).apply();
    }
}
