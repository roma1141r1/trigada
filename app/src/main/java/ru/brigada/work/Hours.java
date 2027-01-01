package ru.brigada.work;
import java.time.*;
import java.util.Locale;

final class Hours {
    static final Hours DEFAULT=new Hours(480,1080);
    static volatile Hours local=DEFAULT;
    final int start,end;
    final long oldLength,length;
    Hours(int start,int end){
        if(start<0||end>1439||start>=end)throw new IllegalArgumentException();
        this.start=start;this.end=end;
        length=elapsed(86400000,false);oldLength=elapsed(86400000,true);
        if(length==0)throw new IllegalArgumentException();
    }
    boolean standard(){return start==480&&end==1080;}
    static Hours of(Rotation r){return r==null?DEFAULT:r.hours;}
    static String fmt(int m){return String.format(Locale.ROOT,"%02d:%02d",m/60,m%60);}
    String range(){return fmt(start)+"–"+fmt(end);}
    int phase(int m,boolean old){
        if(m<start)return 0;
        if(m>=end)return 10;
        int p=1;
        while(p<9&&m>=Shift.edges[p])p++;
        return p==8&&old?9:p;
    }
    int phase(long t,ZoneId z){
        ZonedDateTime d=Instant.ofEpochMilli(t).atZone(z);
        return phase(d.getHour()*60+d.getMinute(),d.toLocalDate().isBefore(Shift.THIRD));
    }
    int boundary(int p,boolean old){
        if(p==0||p==10)return start;
        return p==9||old&&p==7?end:Math.min(end,Shift.edges[p]);
    }
    long coffeeEnd(long t,ZoneId z){
        int p=phase(t,z);
        return Shift.coffee(p)?Shift.at(Instant.ofEpochMilli(t).atZone(z).toLocalDate(),boundary(p,false),z):0;
    }
    long elapsed(long ms,boolean old){
        long total=Math.max(0,Math.min(ms,end*60000L)-start*60000L);
        for(int i=1;i<=7;i+=2){
            if(old&&i==7)break;
            total-=Math.max(0,Math.min(ms,Math.min(end,Shift.edges[i+1])*60000L)-Math.max(start,Shift.edges[i])*60000L);
        }
        return total;
    }
    long today(long t,ZoneId z){
        ZonedDateTime d=Instant.ofEpochMilli(t).atZone(z);
        return elapsed(d.toLocalTime().toNanoOfDay()/1000000L,d.toLocalDate().isBefore(Shift.THIRD));
    }
    int event(int i){return i==0?start:i==7?end:Shift.events[i];}
    String status(){
        int p=phase(System.currentTimeMillis(),ZoneId.systemDefault());
        if(p==0||p==10)return (Lang.english?"Next shift at ":"Начало смены в ")+fmt(start);
        String title=Shift.coffee(p)?(Lang.english?"Coffee until ":"Кофе-тайм до "):p==4?(Lang.english?"Lunch until ":"Обед до "):(Lang.english?"Work until ":"Работа до ");
        return title+fmt(boundary(p,false));
    }
}
