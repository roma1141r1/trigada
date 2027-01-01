package ru.brigada.work;
import java.io.*;
import java.time.*;
import java.util.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;

final class Wire {
    static final SecureRandom rng=new SecureRandom();
    static byte[] random(int n){byte[] b=new byte[n];rng.nextBytes(b);return b;}
    static String code(){return UUID.randomUUID().toString().replace("-","").substring(0,24);}
    static byte[] hash(String s){
        try{return MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    static final class Person {
        String staff="";
        String id,name,request="",cert="",signature="";
        long rev,at;
        final List<Shared.Edit> edits=new ArrayList<>();
        ArrayList<Job> jobs=new ArrayList<>();
        Person(String i,String n,long r,long t){id=i;name=n;rev=r;at=t;}
        boolean customHours(){
            for(Job j:jobs){
                if(!j.hours().standard())return true;
                for(Mark m:j.marks)if(!Hours.of(m.cycle).standard())return true;
            }
            for(Shared.Edit e:edits)if(!Hours.of(e.schedule).standard())return true;
            return false;
        }
        boolean hasCalendar(){
            for(Job j:jobs){
                if(j.rotation!=null&&j.rotation.monthly())return true;
                for(Mark m:j.marks)if(m.cycle!=null&&m.cycle.monthly())return true;
            }
            return false;
        }
        boolean hasCrew(){
            for(Job j:jobs)if(!j.crew.isEmpty())return true;
            return false;
        }
        void editJob(int number,long begin,String title,Map<String,String> selected,long now)throws IOException{
            Job j=jobs.get(jobs.size()-number);
            check(j.begin==begin&&!title.trim().isEmpty()&&title.length()<=160);
            j.assign(id,selected);j.title=title.trim();rev++;at=now;
        }
        Job active(){for(Job j:jobs)if(j.end==0)return j;return null;}
        int activeCount(long t){
            int n=0;
            for(Job j:jobs)if(j.begin<=t&&j.end==0&&!j.paused(t))n++;
            return n;
        }
        int running(){int count=0;for(Job j:jobs)if(j.end==0)count++;return count;}
        void start(String title,long now){
            if(title.trim().isEmpty()||title.length()>160)throw new IllegalArgumentException();
            jobs.add(0,new Job(title,now,0));rev++;at=now;
        }
        void planCoffee(String title,long now,long start,ZoneId zone,Rotation cycle,Map<String,String> selected)throws IOException{
            check(start>now&&cycle.hours.coffeeEnd(now,zone)==start&&cycle.working(start,zone));
            Job j=new Job(title,start,0);
            check(!title.trim().isEmpty()&&title.length()<=160);
            j.zone=zone.getId();j.setRotation(cycle,start);j.assign(id,selected);
            jobs.add(0,j);rev++;at=now;
        }
        // Jobs are prepended, so the index counted from the oldest entry stays stable.
        void finish(int number,long now){
            Job j=jobs.get(jobs.size()-number);
            if(j.end!=0)throw new IllegalStateException();
            j.end=Math.max(now,j.begin);rev++;at=now;
        }
    }
    static final class Mark {
        final long at,coffeeEnd;
        final boolean hold;
        final Rotation cycle;
        Mark(long at,boolean hold,long coffeeEnd,Rotation cycle){
            this.at=at;this.hold=hold;this.coffeeEnd=coffeeEnd;this.cycle=cycle;
        }
        void write(DataOutputStream d)throws IOException{
            d.writeLong(at);d.writeBoolean(hold);d.writeLong(coffeeEnd);
            d.writeBoolean(cycle!=null);
            if(cycle!=null){cycle.write(d);}
        }
        static Mark read(DataInputStream d)throws IOException{
            long at=d.readLong();boolean hold=d.readBoolean();long until=d.readLong();
            Rotation cycle=d.readBoolean()?Rotation.read(d):null;
            return new Mark(at,hold,until,cycle);
        }
    }
    static final class Job {
        String title;long begin,end;
        final LinkedHashMap<String,String> crew=new LinkedHashMap<>();
        void assign(String owner,Map<String,String> selected)throws IOException{
            check(selected.size()<10000&&!selected.containsKey(owner));
            for(Map.Entry<String,String> e:selected.entrySet()){
                check(e.getKey().length()==36&&e.getValue().length()<=40&&!e.getValue().trim().isEmpty());
            }
            crew.clear();crew.putAll(selected);
        }
        String participants(String owner){
            return Lang.t("Участники (")+(1+crew.size())+") · "+owner+(crew.isEmpty()?"":", "+String.join(", ",crew.values()));
        }
        String zone="";
        long extra,overrideFrom,overrideUntil,manualSince,deduct;
        Rotation rotation;
        long checkpoint,carried;
        final ArrayList<Mark> marks=new ArrayList<>();
        void mark(long time){
            long at=Math.max(begin,time);
            if(!marks.isEmpty()&&marks.get(marks.size()-1).at>=at)
                at=marks.remove(marks.size()-1).at;
            marks.add(new Mark(at,manualSince!=0,overrideUntil>at?overrideUntil:0,rotation));
        }
        void history(long now){
            if(!marks.isEmpty())return;
            if(extra!=0||deduct!=0||checkpoint>begin||zone.isEmpty()){mark(now);return;}
            marks.add(new Mark(begin,false,0,rotation));
            if(overrideFrom>=begin&&overrideUntil>overrideFrom)mark(overrideFrom);
            if(manualSince!=0)mark(manualSince);
        }
        Hours hours(){return Hours.of(rotation);}
        boolean off(long t){return rotation!=null&&!rotation.working(t,zoneId());}
        long work(long t){return rotation==null?Shift.workClock(t,zoneId()):rotation.clock(t,zoneId());}
        void setRotation(Rotation r,long t){
            if(end!=0)return;
            if(rotation!=null&&rotation.anchor==r.anchor&&rotation.work==r.work&&rotation.rest==r.rest&&rotation.hours.start==r.hours.start&&rotation.hours.end==r.hours.end)return;
            history(t);long before=counted(t);
            checkpoint=Math.max(begin,t);carried=before;rotation=r;
            extra=deduct=0;
            if(manualSince!=0)manualSince=checkpoint;
            if(overrideUntil>t&&!off(t)){
                overrideFrom=t;
                if(hours().phase(t,zoneId())%2==1)overrideFrom=overrideUntil=0;
                else if(Shift.night(hours().phase(t,zoneId())))overrideUntil=Math.min(overrideUntil,Shift.nightEnd(t,zoneId(),r));
                else if(hours().coffeeEnd(t,zoneId())>0)overrideUntil=Math.min(overrideUntil,hours().coffeeEnd(t,zoneId()));
                else overrideFrom=overrideUntil=0;
            }
            else overrideFrom=overrideUntil=0;
            mark(t);
        }
        ZoneId zoneId(){return zone.isEmpty()?ZoneId.systemDefault():ZoneId.of(zone);}
        boolean paused(long t){
            return end==0&&(t<begin||off(t)||manualSince!=0||(!zone.isEmpty()&&hours().phase(t,zoneId())%2==0&&!(overrideFrom<=t&&t<overrideUntil)));
        }
        void afterCoffee(long now){
            if(!paused(now)||now<begin||off(now)||hours().coffeeEnd(now,zoneId())==0)throw new IllegalStateException();
            if(manualSince==0)return;
            history(now);
            deduct+=Math.max(0,work(now)-work(manualSince));
            manualSince=0;mark(now);
        }
        void setManual(boolean hold,long now,boolean coffeeConfirmed){
            if(off(now)||end!=0||zone.isEmpty()||now<begin)throw new IllegalStateException();
            history(now);
            if(hold){
                if(manualSince!=0)throw new IllegalStateException();
                extra+=overtime(now);overrideFrom=overrideUntil=0;
                manualSince=now;
            }else{
                boolean coffee=Shift.coffee(hours().phase(now,zoneId()));
                if(coffee&&!coffeeConfirmed)throw new IllegalStateException();
                if(manualSince!=0){
                    deduct+=Math.max(0,work(now)-work(manualSince));
                    manualSince=0;
                }else if(!coffee)throw new IllegalStateException();
                if(coffee)resumeCoffee(now);
            }
            mark(now);
        }
        long overtime(long t){return Math.max(0,Math.min(t,overrideUntil)-overrideFrom);}
        void resumeNight(long now){
            long until=Shift.nightEnd(now,zoneId(),rotation);
            if(zone.isEmpty()||now<begin||until<=now||!paused(now))throw new IllegalStateException();
            history(now);
            if(manualSince!=0)setManual(false,now,false);
            extra+=overtime(now);overrideFrom=now;overrideUntil=until;mark(now);
        }
        void resumeCoffee(long now){
            long until=hours().coffeeEnd(now,zoneId());
            if(off(now)||until==0||manualSince!=0||!paused(now))throw new IllegalStateException();
            history(now);extra+=overtime(now);overrideFrom=now;overrideUntil=until;mark(now);
        }
        long counted(long t){
            if(zone.isEmpty())return Math.max(0,t-begin);
            ZoneId z=zoneId();
            if(manualSince!=0)t=Math.min(t,manualSince);
            return Math.max(0,carried+work(t)-work(checkpoint==0?begin:checkpoint)+extra+overtime(t)-deduct);
        }
        String elapsed(long now){
            long sec=counted(end==0?now:end)/1000;
            return String.format(Locale.ROOT,"%02d:%02d:%02d",sec/3600,sec/60%60,sec%60);
        }
        Job(String t,long b,long e){title=t;begin=b;end=e;}
    }
    static class Book extends LinkedHashMap<String,Person>{
        void merge(Book incoming,String me){
            for(Person p:incoming.values()){
                Person old=get(p.id);
                if(!me.equals(p.id)&&(old==null||old.rev<p.rev)) put(p.id,p);
            }
        }
        byte[] pack()throws IOException{
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            DataOutputStream d=new DataOutputStream(b);
            d.writeInt(size());
            for(Person p:values()){
                d.writeUTF(p.id);d.writeUTF(p.name);d.writeLong(p.rev);d.writeLong(p.at);d.writeUTF(p.request);d.writeUTF(p.cert);d.writeUTF(p.signature);
                if(!p.staff.isEmpty()){
                    check(p.staff.matches("[0-9]{1,20}"));d.writeInt(Integer.MIN_VALUE);d.writeUTF(p.staff);
                }
                if(!p.edits.isEmpty()){
                    d.writeInt(-p.edits.size());
                    for(Shared.Edit edit:p.edits)edit.write(d);
                }
                d.writeInt(p.jobs.size());
                for(Job j:p.jobs){d.writeUTF(j.title);
                    if(!j.crew.isEmpty()){
                        d.writeLong(Long.MIN_VALUE+1);d.writeInt(j.crew.size());
                        for(Map.Entry<String,String> e:j.crew.entrySet()){d.writeUTF(e.getKey());d.writeUTF(e.getValue());}
                    }
                    if(!j.marks.isEmpty()){
                        d.writeLong(Long.MIN_VALUE);d.writeInt(j.marks.size());
                        for(Mark m:j.marks)m.write(d);
                    }
                    d.writeLong(j.zone.isEmpty()?j.begin:-j.begin);d.writeLong(j.rotation==null?j.end:~j.end);
                    if(j.rotation!=null){
                        j.rotation.write(d);
                        d.writeLong(j.checkpoint);d.writeLong(j.carried);
                    }
                    if(!j.zone.isEmpty()){d.writeUTF(j.zone);boolean extended=j.manualSince!=0||j.deduct!=0;
                        d.writeLong(extended?~j.extra:j.extra);
                        if(extended){d.writeLong(j.manualSince);d.writeLong(j.deduct);}d.writeLong(j.overrideFrom);d.writeLong(j.overrideUntil);}}
            }
            return b.toByteArray();
        }
    }
    static void check(boolean ok)throws IOException{if(!ok)throw new IOException(Lang.t("Формат или объём журнала"));}
    static Book unpack(byte[] bytes)throws IOException{return decode(bytes,false);}
    static Book decode(byte[] bytes,boolean legacy)throws IOException{
        DataInputStream d=new DataInputStream(new ByteArrayInputStream(bytes));
        Book b=new Book();int n=d.readInt();check(n>0&&n<=10000);
        for(int i=0;i<n;i++){
            Person p=new Person(d.readUTF(),d.readUTF(),d.readLong(),d.readLong());
            if(!legacy){p.request=d.readUTF();p.cert=d.readUTF();p.signature=d.readUTF();}
            check(p.id.length()==36&&p.name.length()<=40&&p.rev>0&&!b.containsKey(p.id));
            int count=d.readInt();
            if(!legacy&&count==Integer.MIN_VALUE){
                p.staff=d.readUTF();check(p.staff.matches("[0-9]{1,20}"));count=d.readInt();
            }
            if(!legacy&&count<0){
                check(count>=-100000);
                for(int k=0;k< -count;k++)p.edits.add(Shared.Edit.read(p.id,d));
                count=d.readInt();
            }
            check(count>=0&&count<=500000);
            for(int k=0;k<count;k++){
                Job j=new Job(d.readUTF(),d.readLong(),0);
                if(j.begin==Long.MIN_VALUE+1&&!legacy){
                    int size=d.readInt();check(size>0&&size<10000);
                    Map<String,String> crew=new LinkedHashMap<>();
                    for(int u=0;u<size;u++)check(crew.put(d.readUTF(),d.readUTF())==null);
                    j.assign(p.id,crew);j.begin=d.readLong();
                }
                if(j.begin==Long.MIN_VALUE&&!legacy){
                    int size=d.readInt();check(size>0&&size<=300000);
                    long prev=0;
                    for(int nMark=0;nMark<size;nMark++){
                        Mark m=Mark.read(d);check(m.at>prev&&m.coffeeEnd>=0);j.marks.add(m);prev=m.at;
                    }
                    j.begin=d.readLong();
                }
                j.end=d.readLong();
                if(j.begin<0&&!legacy){
                    if(j.end<0){
                        j.end=~j.end;j.rotation=Rotation.read(d);
                        j.checkpoint=d.readLong();j.carried=d.readLong();
                        check(j.checkpoint>=-j.begin&&j.carried>=0);
                    }
                    j.begin=-j.begin;j.zone=d.readUTF();j.extra=d.readLong();
                    if(j.extra<0){
                        j.extra=~j.extra;j.manualSince=d.readLong();j.deduct=d.readLong();
                        check((j.manualSince==0||j.manualSince>=j.begin)&&j.deduct>=0);
                    }
                    j.overrideFrom=d.readLong();j.overrideUntil=d.readLong();
                    check(!j.zone.isEmpty()&&j.extra>=0&&j.overrideFrom>=0&&j.overrideUntil>=j.overrideFrom);
                    j.zoneId();
                }
                check(j.title.length()<=160&&j.begin>0&&(j.end==0||j.end>=j.begin));
                p.jobs.add(j);
            }
            b.put(p.id,p);
        }
        check(d.available()==0);return b;
    }
    static byte[] crypt(int mode,byte[] key,byte[] nonce,byte[] a,byte[] b,byte[] data)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));
        c.updateAAD(a);c.updateAAD(b);return c.doFinal(data);
    }
    static byte[] read(DataInputStream d,int n)throws IOException{
        check(n>=0&&n<=8388608);byte[] b=new byte[n];d.readFully(b);return b;
    }
    static final class Link {
        long localVersion,peerVersion;
        static final String CREW="@trigada-crew-1";
        final DataInputStream in;final DataOutputStream out;
        final byte[] mine=random(16),other,key;
        Link(InputStream i,OutputStream o,String code)throws Exception{
            in=new DataInputStream(i);out=new DataOutputStream(o);key=hash("Brigada2"+code);
            out.write(mine);out.flush();other=read(in,16);check(!Arrays.equals(mine,other));
        }
        void send(byte[] data)throws Exception{
            byte[] nonce=random(12),box=crypt(1,key,nonce,mine,other,data);
            check(box.length<=8388608);out.write(nonce);out.writeInt(box.length);out.write(box);out.flush();
        }
        byte[] receive()throws Exception{
            byte[] nonce=read(in,12);return crypt(2,key,nonce,other,mine,read(in,in.readInt()));
        }
        // Send only profiles changed since the last known revision.
        byte[] versions(Book b)throws IOException{
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();
            DataOutputStream d=new DataOutputStream(buffer);
            d.writeUTF(CREW);d.writeLong(7);
            if(localVersion!=0){d.writeUTF(Distribution.FEATURE);d.writeLong(localVersion);}
            for(Person p:b.values()){d.writeUTF(p.id);d.writeLong(p.rev);}
            return buffer.toByteArray();
        }
        Book delta(Book b,byte[] versions)throws IOException{
            Book diff=new Book();diff.putAll(b);
            DataInputStream d=new DataInputStream(new ByteArrayInputStream(versions));
            boolean custom=false,numbers=false,supportsCrew=false,calendar=false,shared=false,timers=false,plans=false;
            while(d.available()>0){
                String id=d.readUTF();long rev=d.readLong();
                if(id.equals(CREW)){supportsCrew=true;calendar=rev>=2;shared=rev>=3;timers=rev>=4;plans=rev>=5;custom=rev>=7;numbers=rev>=6;continue;}
                if(id.equals(Distribution.FEATURE)){peerVersion=rev;continue;}
                Person p=b.get(id);if(p!=null&&p.rev<=rev)diff.remove(id);
            }
            // Keep signed records intact. Older clients can still receive the APK.
            if(!custom)diff.values().removeIf(Person::customHours);
            if(!numbers)diff.values().removeIf(p->!p.staff.isEmpty());
            if(!supportsCrew)diff.values().removeIf(Person::hasCrew);
            if(!calendar)diff.values().removeIf(Person::hasCalendar);
            if(!shared)diff.values().removeIf(p->!p.edits.isEmpty());
            if(!timers)diff.values().removeIf(p->p.edits.stream().anyMatch(e->e.action!=0));
            if(!plans)diff.values().removeIf(p->p.edits.stream().anyMatch(e->e.action==Shared.PLAN));
            return diff;
        }
        Book sync(Book b,boolean client)throws Exception{
            if(client)send(versions(b));
            Book diff=delta(b,receive());
            if(!client)send(versions(b));
            if(client)send(diff.pack());
            byte[] data=receive();
            Book updates=Arrays.equals(data,new byte[4])?new Book():unpack(data);
            if(!client){send(diff.pack());check(receive().length==0);}else send(new byte[0]);
            return updates;
        }
    }
}
