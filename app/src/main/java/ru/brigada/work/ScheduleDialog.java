package ru.brigada.work;
import android.app.*;
import android.widget.*;

final class ScheduleDialog {
    static String label(){return Lang.english?"Workday and briefing":"Рабочий день и планёрка";}
    static String summary(){
        int time=Store.pref.getInt("briefMinute",-1);
        return Hours.local.range()+(time<0?"":"  ·  "+(Lang.english?"Briefing ":"Планёрка ")+Hours.fmt(time));
    }
    static void show(Main a){
        boolean en=Lang.english;
        LinearLayout box=a.box(null,false,20);
        ScrollView sc=new ScrollView(a);sc.addView(box);
        int time=Store.pref.getInt("briefMinute",-1);
        int[] value={Hours.local.start,time<0?Hours.local.start:time,Hours.local.end};
        CheckBox enable=new CheckBox(a);
        enable.setText(en?"Start briefing automatically":"Запускать планёрку автоматически");
        enable.setTextColor(a.ink);enable.setChecked(time>=0);
        String[] names=en?new String[]{"Shift starts","Briefing starts","Shift ends"}:new String[]{"Начало рабочего дня","Начало планёрки","Конец рабочего дня"};
        for(int i=0;i<3;i++){
            final int k=i;
            a.text(box,names[k],14,a.gray,true);
            Button b=a.button(box,Hours.fmt(value[k]),()->{});
            b.setOnClickListener(v->new TimePickerDialog(a,(picker,h,m)->{
                value[k]=h*60+m;b.setText(Hours.fmt(value[k]));
                if(k==1)enable.setChecked(true);
            },value[k]/60,value[k]%60,true).show());
            if(i==1)box.addView(enable);
            a.space(box,10);
        }
        a.text(box,en?"This phone only. Finish the briefing manually. If the time has passed, it starts on the next workday.":"Для этого телефона. Завершайте планёрку вручную. Если время уже прошло, первый запуск будет в следующий рабочий день.",14,a.gray,false);
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle(label()).setView(sc)
            .setPositiveButton(Lang.t("Сохранить"),null).setNegativeButton(Lang.t("Отмена"),null).show();
        dlg.getButton(-1).setOnClickListener(v->{
            try{
                Hours h=new Hours(value[0],value[2]);
                int meeting=enable.isChecked()?value[1]:-1;
                if(meeting>=0&&h.phase(meeting,false)%2==0){
                    a.toast(en?"Choose a briefing time within work hours outside breaks":"Планёрка должна начинаться в рабочее время вне перерывов");return;
                }
                synchronized(Store.class){
                    if(h.start!=Hours.local.start||h.end!=Hours.local.end){
                        Store.rotation(Roster.get(a).withHours(h));
                        Idle.cancel(a);
                    }
                    if(meeting!=time)Store.pref.edit().putInt("briefMinute",meeting)
                        .putLong("briefEnabled",System.currentTimeMillis()/60000*60000).apply();
                }
                dlg.dismiss();Exchange.schedule(a);a.updateAlerts();a.refresh();a.toast(summary());
            }catch(IllegalArgumentException e){
                a.toast(en?"Choose a daytime interval with working time":"Конец должен быть позже начала. В смене нужно рабочее время");
            }catch(Exception e){a.toast(Lang.t("Не удалось применить график"));}
        });
    }
}
