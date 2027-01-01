package ru.brigada.work;
import java.time.*;
import java.time.format.DateTimeFormatter;

final class Rotation {
    static final LocalDate FIRST=LocalDate.of(2026,12,15);
    static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("dd.MM.yyyy");
    final long anchor;
    final int work,rest;
    final Hours hours;
    Rotation(long start,int on,int off){this(start,on,off,Hours.DEFAULT);}
    Rotation withHours(Hours h){return new Rotation(anchor,work,rest,h);}
    void write(java.io.DataOutputStream d)throws java.io.IOException{
        d.writeLong(anchor);
        if(!hours.standard()){
            d.writeInt(-32);d.writeInt(hours.start);d.writeInt(hours.end);
        }
        d.writeInt(work);d.writeInt(rest);
    }
    static Rotation read(java.io.DataInputStream d)throws java.io.IOException{
        long a=d.readLong();int on=d.readInt();
        if(on!=-32)return new Rotation(a,on,d.readInt());
        Hours h=new Hours(d.readInt(),d.readInt());
        return new Rotation(a,d.readInt(),d.readInt(),h);
    }
    Rotation(long start,int on,int off,Hours h){
        hours=h;
        if((!(on==0&&off==0)&&(on<1||on>366||off<1||off>366))||Math.abs((double)start)>3650000)throw new IllegalArgumentException();
        anchor=start;work=on;rest=off;
    }
    boolean monthly(){return work==0;}
    static Rotation configured(long anchor,int on,int off,boolean explicit){
        if(!explicit&&(on==30||on==31)&&(off==30||off==31))return new Rotation(anchor,0,0);
        return new Rotation(anchor,on,off);
    }
    LocalDate first(){return LocalDate.ofEpochDay(anchor);}
    long month(LocalDate d){
        LocalDate a=first();
        long n=12L*(d.getYear()-a.getYear())+d.getMonthValue()-a.getMonthValue();
        return d.getDayOfMonth()<Math.min(a.getDayOfMonth(),d.lengthOfMonth())?n-1:n;
    }
    // Prefix sums for alternating months in the 400-year Gregorian cycle.
    private static final class CalendarDays {
        static final int[][] prefix=new int[32][4801];
        static {
            for(int day=1;day<=31;day++){
                LocalDate origin=LocalDate.of(2000,1,day);
                for(int m=0;m<4800;m++)
                    prefix[day][m+1]=prefix[day][m]+(m%2==0?(int)(origin.plusMonths(m+1).toEpochDay()-origin.plusMonths(m).toEpochDay()):0);
            }
        }
        static long even(LocalDate boundary,int day){
            long m=12L*(boundary.getYear()-2000)+boundary.getMonthValue()-1;
            int[] row=prefix[day];
            return Math.floorDiv(m,4800L)*row[4800]+row[(int)Math.floorMod(m,4800L)];
        }
    }
    long calendarDays(LocalDate d){
        LocalDate a=first();long n=month(d);
        LocalDate start=a.plusMonths(n);
        long worked=CalendarDays.even(start,a.getDayOfMonth())-CalendarDays.even(a,a.getDayOfMonth());
        if(a.getMonthValue()%2==0)worked=start.toEpochDay()-anchor-worked;
        return worked+(n%2==0?d.toEpochDay()-start.toEpochDay():0);
    }
    int index(LocalDate date){return (int)Math.floorMod(date.toEpochDay()-anchor,(long)work+rest);}
    boolean working(LocalDate d){return monthly()?month(d)%2==0:index(d)<work;}
    boolean working(long t,ZoneId z){return working(Instant.ofEpochMilli(t).atZone(z).toLocalDate());}
    LocalDate change(LocalDate d){
        if(monthly())return first().plusMonths(month(d)+1);
        int i=index(d);
        return d.plusDays((i<work?work:work+rest)-i);
    }
    static String remaining(long days){
        if(Lang.english&&days>0)return days+(days==1?" day":" days")+" left on rotation";
        if(days==0)return Lang.t("Сегодня последний день вахты");
        long last=days%10,pair=days%100;
        boolean one=last==1&&pair!=11;
        String unit=one?Lang.t("день"):last>=2&&last<=4&&(pair<12||pair>14)?Lang.t("дня"):Lang.t("дней");
        return Lang.t("До конца вахты ")+(one?Lang.t("остался "):Lang.t("осталось "))+days+" "+unit;
    }
    String describe(LocalDate today){
        boolean on=working(today);
        LocalDate next=change(today);
        long total=monthly()?next.toEpochDay()-first().plusMonths(month(today)).toEpochDay():(on?work:rest);
        long current=total-(next.toEpochDay()-today.toEpochDay())+1;
        return (on?Lang.t("Вахта "):Lang.t("Межвахта "))+current+Lang.t(" из ")+total+(on?Lang.t(" · по ")+FORMAT.format(next.minusDays(1))+"\n"+remaining(total-current):Lang.t(" · выход ")+FORMAT.format(next));
    }
    long next(long now,int event,int lead,ZoneId z){
        LocalDate date=Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        int minute=hours.event(event)-lead;
        if(Shift.at(date,minute,z)<=now)date=date.plusDays(1);
        if(!working(date))date=change(date);
        return Shift.at(date,minute,z);
    }
    long workedDays(LocalDate d){
        if(monthly())return calendarDays(d);
        long cycles=Math.floorDiv(d.toEpochDay()-anchor,(long)work+rest);
        return cycles*work+Math.min(work,index(d));
    }
    long clock(long t,ZoneId zone){
        LocalDate d=Instant.ofEpochMilli(t).atZone(zone).toLocalDate();
        long days=workedDays(d);
        long newDays=d.isAfter(Shift.THIRD)?days-workedDays(Shift.THIRD):0;
        return days*hours.oldLength-newDays*(hours.oldLength-hours.length)+(working(d)?hours.today(t,zone):0);
    }
}
