package ru.brigada.work;

import android.app.*;
import android.view.*;
import android.widget.*;
import java.time.*;

final class PastForm {
    final Main a;
    final boolean en=Lang.english;
    final ZoneId zone=ZoneId.systemDefault();
    final CheckBox manual,subtract;
    final LinearLayout panel;
    final TextView preview;
    final Button[] dates=new Button[2],times=new Button[2];
    final LocalDateTime[] values=new LocalDateTime[2];

    PastForm(Main screen,LinearLayout parent,boolean onlyPast){
        a=screen;
        values[1]=LocalDateTime.now(zone).withSecond(0).withNano(0);
        values[0]=values[1].minusHours(1);
        manual=new CheckBox(a);manual.setTextColor(a.ink);
        manual.setText(en?"Add a past job":"Задним числом");
        manual.setChecked(onlyPast);manual.setEnabled(!onlyPast);parent.addView(manual);
        panel=a.box(parent,false,0);
        for(int i=0;i<2;i++){
            int n=i;
            a.text(panel,Lang.t(i==0?"Начало":"Конец"),14,a.gray,true);
            LinearLayout row=a.box(panel,true,0);
            dates[i]=a.compact(row,"",()->date(n),false);
            dates[i].setLayoutParams(new LinearLayout.LayoutParams(0,a.dp(46),1.6f));
            row.addView(new View(a),a.dp(6),1);
            times[i]=a.compact(row,"",()->time(n),false);
        }
        subtract=new CheckBox(a);subtract.setTextColor(a.ink);
        subtract.setText(en?"Deduct coffee and lunch breaks":"Вычесть кофе и обед");
        subtract.setOnCheckedChangeListener((v,on)->update());panel.addView(subtract);
        preview=a.text(panel,"",15,a.green,true);
        a.text(panel,en?"Saves a finished job. Running timers stay unchanged.":"Работа сохранится завершённой. Текущие таймеры продолжат идти.",13,a.gray,false);
        panel.setVisibility(onlyPast?View.VISIBLE:View.GONE);update();
    }
    void date(int i){
        LocalDate d=values[i].toLocalDate();
        DatePickerDialog picker=new DatePickerDialog(a,(v,y,m,n)->{
            LocalDate next=LocalDate.of(y,m+1,n);
            if(i==0&&values[1].toLocalDate().equals(values[0].toLocalDate()))
                values[1]=next.atTime(values[1].toLocalTime());
            values[i]=next.atTime(values[i].toLocalTime());update();
        },d.getYear(),d.getMonthValue()-1,d.getDayOfMonth());
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());picker.show();
    }
    void time(int i){
        new TimePickerDialog(a,(v,h,m)->{
            values[i]=values[i].toLocalDate().atTime(h,m);update();
        },values[i].getHour(),values[i].getMinute(),true).show();
    }
    long at(int i){return values[i].atZone(zone).toInstant().toEpochMilli();}
    String update(){
        for(int i=0;i<2;i++){
            dates[i].setText(Rotation.FORMAT.format(values[i]));
            times[i].setText(Hours.fmt(values[i].getHour()*60+values[i].getMinute()));
        }
        long start=at(0),end=at(1),now=System.currentTimeMillis();
        String error=null;
        if(start<=0||zone.getRules().getValidOffsets(values[0]).isEmpty()||zone.getRules().getValidOffsets(values[1]).isEmpty())
            error=en?"Check the date and time":"Проверьте дату и время";
        else if(end<=start)error=en?"End must follow start. For overnight jobs change the end date.":"Конец должен быть позже начала. Для ночной работы измените дату окончания.";
        else if(end>now)error=en?"End time is in the future":"Время окончания ещё не наступило";
        long rest=error==null?PastJob.breaks(start,end,zone,Hours.local):0;
        subtract.setVisibility(rest>0?View.VISIBLE:View.GONE);
        long duration=end-start-(subtract.isChecked()?rest:0);
        if(error==null&&duration<=0)error=en?"No time left after breaks":"После вычета перерывов не осталось времени";
        preview.setTextColor(error==null?a.green:a.tripColor());
        preview.setText(error==null?(en?"Time worked · ":"К учёту · ")+Timeline.time(duration):error);
        return error;
    }
}
