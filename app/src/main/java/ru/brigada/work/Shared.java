package ru.brigada.work;
import java.io.*;
import java.util.*;
import static ru.brigada.work.Wire.*;

// A change travels inside the editor's signed profile. Never rewrite another signature.
final class Shared {
    static final int PAUSE=1,RESUME=2,COFFEE=3,NIGHT=4,FINISH=5,ROSTER=6,PLAN=7;
    static final class Edit {
        int action;
        Rotation schedule;
        final String editor,owner,title;
        final int number;
        final long begin,stamp;
        final Map<String,String> changes=new LinkedHashMap<>();
        Edit(String editor,String owner,int number,long begin,long stamp,String title){
            this.editor=editor;this.owner=owner;this.number=number;this.begin=begin;this.stamp=stamp;this.title=title;
        }
        void write(DataOutputStream d)throws IOException{
            d.writeUTF(owner);d.writeInt(number);d.writeLong(begin);d.writeLong(stamp);d.writeUTF(title);
            if(action!=0){
                d.writeInt(-action);
                if(action==ROSTER){d.writeLong(schedule.anchor);d.writeInt(schedule.work);d.writeInt(schedule.rest);}
                return;
            }
            d.writeInt(changes.size());
            for(Map.Entry<String,String> e:changes.entrySet()){d.writeUTF(e.getKey());d.writeUTF(e.getValue());}
        }
        static Edit read(String editor,DataInputStream d)throws IOException{
            Edit x=new Edit(editor,d.readUTF(),d.readInt(),d.readLong(),d.readLong(),d.readUTF());
            check(x.owner.length()==36&&x.number>0&&x.begin>0&&x.stamp>0&&x.stamp<253402300800000L);
            check(x.title.length()<=160&&(x.title.isEmpty()||!x.title.trim().isEmpty()));
            int count=d.readInt();
            if(count<0){
                check(count>=-PLAN&&x.title.isEmpty());
                x.action=-count;
                if(x.action==ROSTER){
                    check(editor.equals(x.owner));
                    x.schedule=new Rotation(d.readLong(),d.readInt(),d.readInt());
                }
                return x;
            }
            check(count<=20000);
            for(int i=0;i<count;i++){
                String id=d.readUTF(),name=d.readUTF();
                check(!id.equals(x.owner)&&id.length()==36&&name.length()<=40&&x.changes.put(id,name)==null);
            }
            return x;
        }
        Job target(Book b){
            Person p=b.get(owner);
            if(p==null||number<1||number>p.jobs.size())return null;
            Job j=p.jobs.get(p.jobs.size()-number);
            return j.begin==begin?j:null;
        }
        boolean applyTimer(Job j){
            if(action==FINISH&&j.end==0&&stamp<j.begin&&Shift.coffeeEnd(stamp,j.zoneId())==j.begin){
                j.end=j.begin;return true;
            }
            if(j.end!=0||stamp<j.begin||stamp<j.checkpoint||
                (!j.marks.isEmpty()&&stamp<j.marks.get(j.marks.size()-1).at))return false;
            if(action==FINISH){j.end=stamp;return true;}
            if(action==ROSTER){
                if(!owner.equals(editor))return false;
                j.setRotation(schedule,stamp);return true;
            }
            if(j.off(stamp)||j.zone.isEmpty())return false;
            int phase=Shift.phase(stamp,j.zoneId());
            if(action==PAUSE){
                if(j.manualSince!=0)return false;
                j.setManual(true,stamp,false);
            }else{
                if(!j.paused(stamp))return false;
                if(action==PLAN&&Shift.coffee(phase))j.afterCoffee(stamp);
                else if(action==NIGHT&&Shift.night(phase))j.resumeNight(stamp);
                else if(action==COFFEE&&Shift.coffee(phase))j.setManual(false,stamp,true);
                else if(action==RESUME&&j.manualSince!=0&&!Shift.coffee(phase)&&!Shift.night(phase))
                    j.setManual(false,stamp,false);
                else return false;
            }
            return true;
        }
        void apply(Book b){
            Job j=target(b);
            if(j==null||!canEdit(owner,j,editor))return;
            if(action!=0){applyTimer(j);return;}
            if(!title.isEmpty())j.title=title;
            for(Map.Entry<String,String> e:changes.entrySet()){
                if(e.getValue().isEmpty())j.crew.remove(e.getKey());
                else j.crew.put(e.getKey(),e.getValue());
            }
        }
    }
    static boolean canEdit(String owner,Job j,String editor){
        return owner.equals(editor)||j.crew.containsKey(editor);
    }
    static Book view(Book raw)throws IOException{
        List<Edit> list=new ArrayList<>();
        for(Person p:raw.values())list.addAll(p.edits);
        if(list.isEmpty())return raw;
        Book copy=unpack(raw.pack());
        list.sort(Comparator.comparingLong((Edit x)->x.stamp).thenComparing(x->x.editor));
        for(Edit e:list)e.apply(copy);
        return copy;
    }
    static final class Entry {
        final Person owner;
        final Job job;
        final int number;
        Entry(Person owner,int i){
            this.owner=owner;job=owner.jobs.get(i);number=owner.jobs.size()-i;
        }
    }
    static List<Entry> ordered(Book view,String id,long now,boolean history){
        List<Entry> rows=new ArrayList<>();
        for(Person p:view.values())for(int i=0;i<p.jobs.size();i++){
            Job j=p.jobs.get(i);
            if((history||j.end==0)&&canEdit(p.id,j,id))rows.add(new Entry(p,i));
        }
        rows.sort(Comparator.comparingInt((Entry e)->e.job.end!=0?2:e.job.paused(now)?1:0)
            .thenComparing((a,b)->Long.compare(b.job.begin,a.job.begin))
            .thenComparing(e->e.owner.id));
        return rows;
    }
    static boolean hasTimer(Book raw,String owner,int number){
        for(Person p:raw.values())for(Edit e:p.edits)
            if(e.action!=0&&e.number==number&&owner.equals(e.owner))return true;
        return false;
    }
    static Person involved(Book view,String id){
        Person me=view.get(id);
        if(me==null)return null;
        Person result=new Person(id,me.name,me.rev,me.at);
        for(Person owner:view.values())for(Job j:owner.jobs)
            if(j.end==0&&canEdit(owner.id,j,id))result.jobs.add(j);
        result.jobs.sort((a,b)->Long.compare(b.begin,a.begin));
        return result;
    }
    static long nextStamp(Book raw,String owner,int number,long begin,long now){
        long stamp=now;
        for(Person p:raw.values())for(Edit e:p.edits)
            if(e.owner.equals(owner)&&e.number==number&&e.begin==begin)stamp=Math.max(stamp,e.stamp+1);
        return stamp;
    }
    static void control(Book raw,String editor,String owner,int number,long begin,int action,long now,Rotation schedule)throws IOException{
        Person p=raw.get(editor);check(p!=null&&action>=PAUSE&&action<=PLAN);
        long stamp=nextStamp(raw,owner,number,begin,now);
        check(stamp<253402300800000L);
        Edit e=new Edit(editor,owner,number,begin,stamp,"");
        e.action=action;e.schedule=schedule;
        Book projected=view(raw);
        if(projected==raw)projected=unpack(raw.pack());
        Job current=e.target(projected);
        check(current!=null&&canEdit(owner,current,editor)&&e.applyTimer(current));
        p.edits.add(e);p.rev++;p.at=now;
    }
    static void edit(Book raw,String editor,String owner,int number,Job original,String title,Map<String,String> chosen,long now)throws IOException{
        Person p=raw.get(editor);check(p!=null);
        long stamp=now;
        for(Person person:raw.values())for(Edit e:person.edits)
            if(owner.equals(e.owner)&&e.number==number&&original.begin==e.begin)stamp=Math.max(stamp,e.stamp+1);
        title=title.trim();check(!title.isEmpty()&&title.length()<=160&&stamp<253402300800000L);
        Edit edit=new Edit(editor,owner,number,original.begin,stamp,title.equals(original.title)?"":title);
        Job current=edit.target(view(raw));
        check(current!=null&&canEdit(owner,current,editor));
        if(!edit.title.isEmpty()&&!current.title.equals(original.title)&&!current.title.equals(title))
            throw new IOException("stale");
        new Job(title,original.begin,0).assign(owner,chosen);
        for(String id:original.crew.keySet())if(!chosen.containsKey(id))edit.changes.put(id,"");
        for(String id:chosen.keySet())if(!original.crew.containsKey(id))edit.changes.put(id,chosen.get(id));
        if(edit.title.isEmpty()&&edit.changes.isEmpty())return;
        p.edits.add(edit);p.rev++;p.at=now;
    }
}
