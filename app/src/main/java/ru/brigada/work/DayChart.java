package ru.brigada.work;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.view.*;
import android.graphics.*;
import android.os.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.Timeline.*;

final class DayChart {
    final Main a;
    final Dialog dialog;
    final int[] colors;
    final LinearLayout list;
    final ScrollView scroll;
    final TextView staff,calendar,next;
    final Map<Job,String> authors=new IdentityHashMap<>();
    String id;
    LocalDate day=LocalDate.now();
    int version=-1;
    long minute=-1;
    final DateTimeFormatter hm=DateTimeFormatter.ofPattern("HH:mm:ss");
    DayChart(Main activity,String who){
        a=activity;id=who;
        colors=a.light?new int[]{0xff007962,0xff7153b5,0xffaa5700,0xff285fae,0xff758187,0xff008f91}:
            new int[]{0xff54d9ae,0xffc2a5ff,0xffffb65c,0xff78afff,0xff939ea5,0xff4dd9f2};
        dialog=new Dialog(a,a.light?R.style.Day:R.style.Amoled);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window win=dialog.getWindow();
        win.setDecorFitsSystemWindows(false);
        LinearLayout root=a.box(null,false,0);root.setBackgroundColor(a.canvas);
        root.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left+a.dp(16),i.top+a.dp(6),i.right+a.dp(16),i.bottom);return w;
        });
        LinearLayout title=line(root);
        weight(a.text(title,Lang.t("Диаграмма смены"),21,a.ink,true));
        control(title,"×",Lang.t("Закрыть"),dialog::dismiss);
        staff=a.text(root,"",16,a.green,true);
        staff.setMinHeight(a.dp(42));staff.setGravity(Gravity.CENTER_VERTICAL);staff.setOnClickListener(v->choose());
        LinearLayout dates=line(root);dates.setBackground(a.bg(a.soft,12));
        control(dates,"‹",Lang.t("Предыдущий день"),()->set(day.minusDays(1)));
        calendar=a.text(dates,"",16,a.ink,true);weight(calendar);calendar.setGravity(Gravity.CENTER);
        calendar.setMinHeight(a.dp(46));calendar.setOnClickListener(v->pick());
        next=control(dates,"›",Lang.t("Следующий день"),()->set(day.plusDays(1)));
        scroll=new ScrollView(a);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        list=a.box(null,false,0);scroll.addView(list);
        dialog.setContentView(root);dialog.show();win.setLayout(-1,-1);
        win.getInsetsController().setSystemBarsAppearance(a.light?24:0,24);
        refresh();
    }
    LinearLayout line(LinearLayout box){
        LinearLayout l=a.box(box,true,0);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void weight(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    TextView control(LinearLayout l,String label,String desc,Runnable action){
        TextView t=a.text(l,label,26,a.green,false);t.setGravity(Gravity.CENTER);
        t.setContentDescription(desc);t.setLayoutParams(new LinearLayout.LayoutParams(a.dp(46),a.dp(46)));
        t.setOnClickListener(v->action.run());return t;
    }
    void choose(){
        List<Person> people=new ArrayList<>(Store.book.values());
        String[] names=new String[people.size()];
        for(int i=0;i<names.length;i++)names[i]=WorkIcon.badge(Shared.involved(Store.book,people.get(i).id),System.currentTimeMillis())+"  "+people.get(i).name;
        new AlertDialog.Builder(a).setTitle(Lang.t("Сотрудник")).setItems(names,(d,i)->{
            id=people.get(i).id;set(day);
        }).show();
    }
    void pick(){
        DatePickerDialog d=new DatePickerDialog(a,(v,y,m,n)->set(LocalDate.of(y,m+1,n)),
            day.getYear(),day.getMonthValue()-1,day.getDayOfMonth());
        d.getDatePicker().setMaxDate(System.currentTimeMillis());d.show();
    }
    void set(LocalDate d){
        if(d.isAfter(LocalDate.now()))return;
        day=d;scroll.scrollTo(0,0);minute=-1;refresh();
    }
    void legend(LinearLayout l,String title,int k){
        TextView t=a.text(l,"● "+title,13,colors[k],true);weight(t);
    }
    void refresh(){
        if(!dialog.isShowing())return;
        long now=System.currentTimeMillis();
        if(minute==now/60000&&version==Store.change)return;
        minute=now/60000;version=Store.change;
        Book snapshot=Store.book;
        Person user=snapshot.get(id);if(user==null)return;
        Person p=new Person(user.id,user.name,user.rev,user.at);
        authors.clear();
        for(Shared.Entry entry:Shared.ordered(snapshot,id,now,true)){
            p.jobs.add(entry.job);authors.put(entry.job,entry.owner.name);
        }
        boolean today=day.equals(LocalDate.now());
        staff.setText(WorkIcon.badge(p,now)+"  "+(id.equals(Store.id)?Lang.t("Я · "):"")+p.name+"  ▾");
        calendar.setText((today?Lang.t("Сегодня · "):"")+Rotation.FORMAT.format(day)+"  ▾");
        next.setEnabled(!today);next.setAlpha(today?0.2f:1f);
        Timeline chart=new Timeline(p,day,now);
        list.removeAllViews();a.space(list,12);
        if(!id.equals(Store.id))a.text(list,Lang.t("Данные на ")+a.date(p.at)+Lang.t(" · открытые работы по последнему статусу"),13,a.gray,false);
        LinearLayout total=line(list);
        weight(a.text(total,chart.partial?Lang.t("Подтверждено"):Lang.t("Занято за смену"),16,a.ink,true));
        TextView value=a.text(total,Timeline.time(chart.busy),21,a.green,true);
        value.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
        a.text(list,Lang.t("Параллельные работы учтены один раз"),13,a.gray,false);
        a.space(list,10);
        LinearLayout legend=line(list);legend(legend,Lang.t("Работа"),WORK);legend(legend,Lang.t("Пауза"),PAUSE);legend(legend,Lang.t("Кофе"),COFFEE);legend(legend,Lang.t("Обед"),LUNCH);
        ZoneId overviewZone=chart.rows.isEmpty()?ZoneId.systemDefault():chart.rows.get(0).job.zoneId();
        boolean mixed=false;
        for(Row r:chart.rows)if(Shift.at(day,480,r.job.zoneId())!=Shift.at(day,480,overviewZone))mixed=true;
        list.addView(new Track(overviewZone,mixed?Collections.emptyList():chart.union,true,Lang.t("Смена с 08:00 до 18:00 с перерывами")),-1,a.dp(64));
        if(mixed)a.text(list,Lang.t("Разные часовые пояса. Каждая строка показана по местному времени начала работы."),13,a.gray,false);
        a.text(list,Lang.t("Кофе  10:00–10:30, 15:00–15:30, 17:00–17:30")+(day.isBefore(Shift.THIRD)?"":", 17:00–17:30"),14,colors[COFFEE],true);
        a.text(list,Lang.t("Обед  12:00–13:30"),14,colors[LUNCH],true);
        boolean extra=false;
        for(Row r:chart.rows)for(Span s:r.spans)if(s.kind==EXTRA)extra=true;
        if(extra)a.text(list,Lang.t("● Работа в кофе-тайм"),13,colors[EXTRA],true);
        if(chart.partial)a.text(list,Lang.t("Серым отмечены старые интервалы без точной истории пауз. В итог они не включены."),13,a.gray,false);
        a.space(list,14);
        if(chart.rows.isEmpty()){
            a.text(list,Lang.t("За этот день нет работ в интервале 08:00–18:00."),16,a.gray,false);
        }else{
            a.text(list,Lang.t("Нажмите на работу для разбивки по времени"),13,a.gray,false);
            for(Row r:chart.rows){
                a.space(list,10);
                LinearLayout box=a.box(list,false,0);
                LinearLayout heading=line(box);
                weight(a.text(heading,WorkIcon.label(r.job),16,a.jobColor(r.job),true));
                a.text(heading,r.partial?Lang.t("Нет детализации"):Timeline.time(r.worked),14,a.green,true);
                if(mixed)a.text(box,r.job.zoneId().getId(),12,a.gray,false);
                box.addView(new Track(r.job.zoneId(),r.spans,false,Lang.title(r.job.title)+" · "+Timeline.time(r.worked)),-1,a.dp(34));
                box.setOnClickListener(v->details(r));
            }
        }
        if(!chart.nights.isEmpty()){
            a.space(list,16);
            LinearLayout header=line(list);
            weight(a.text(header,Lang.t("Ночные работы"),17,a.ink,true));
            a.text(header,Timeline.time(chart.nightBusy),17,a.green,true);
            a.text(list,Lang.t("За выбранную дату · нажмите для разбивки"),13,a.gray,false);
            for(Row row:chart.nights){
                LinearLayout entry=line(list);
                weight(a.text(entry,WorkIcon.label(row.job),16,a.jobColor(row.job),true));
                a.text(entry,Timeline.time(row.worked),14,a.green,true);
                entry.setOnClickListener(v->details(row));
            }
        }
        a.space(list,20);
    }
    void details(Row row){
        ScrollView sc=new ScrollView(a);LinearLayout l=a.box(null,false,18);sc.addView(l);
        ZoneId zone=row.job.zoneId();
        a.text(l,Rotation.FORMAT.format(day)+" · "+zone.getId(),13,a.gray,false);
        String owner=authors.get(row.job);
        if(owner!=null&&!row.job.crew.isEmpty())a.text(l,row.job.participants(owner),15,a.ink,true);
        for(Span s:row.spans){
            a.space(l,10);
            String from=hm.format(Instant.ofEpochMilli(s.start).atZone(zone)),to=hm.format(Instant.ofEpochMilli(s.end).atZone(zone));
            a.text(l,from+" – "+to,16,a.ink,true);
            a.text(l,Lang.t(Timeline.names[s.kind])+" · "+Timeline.time(s.end-s.start),15,colors[s.kind],true);
        }
        new AlertDialog.Builder(a).setTitle(Lang.title(row.job.title)).setView(sc).setPositiveButton(Lang.t("Закрыть"),null).show();
    }
    final class Track extends View {
        final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        final List<Span> spans;final boolean overview;
        final long base;final ZoneId zone;
        Track(ZoneId z,List<Span> s,boolean all,String description){
            super(a);spans=s;overview=all;zone=z;
            base=Shift.at(day,480,zone);
            setContentDescription(description);
        }
        float x(long t){return (float)((t-base)/36000000.0*getWidth());}
        protected void onDraw(Canvas c){
            int w=getWidth(),top=a.dp(overview?26:5),bottom=getHeight()-a.dp(overview?9:5);
            brush.setColor(a.light?0xffe0e7e9:0xff1b2429);
            c.drawRoundRect(0,top,w,bottom,a.dp(5),a.dp(5),brush);
            for(int i=1;i+1<Shift.edges.length;i+=2){
                if(i==7&&day.isBefore(Shift.THIRD))continue;
                brush.setColor(colors[i==3?LUNCH:COFFEE]);brush.setAlpha(overview?220:90);
                c.drawRect(w*(Shift.edges[i]-480)/600f,top,w*(Shift.edges[i+1]-480)/600f,bottom,brush);
            }
            for(int hour=0;hour<=10;hour++){
                float x=w*hour/10f;
                brush.setColor(a.gray);brush.setAlpha(80);c.drawLine(x,top,x,bottom,brush);
                if(overview&&hour%2==0){
                    brush.setColor(a.gray);brush.setTextSize(a.dp(12));
                    brush.setTextAlign(hour==0?Paint.Align.LEFT:hour==10?Paint.Align.RIGHT:Paint.Align.CENTER);
                    c.drawText(hour==0?"08:00":(8+hour)+":00",x,a.dp(17),brush);
                }
            }
            float inset=a.dp(overview?6:4);
            for(Span s:spans){
                if(s.kind==COFFEE||s.kind==LUNCH)continue;
                float left=x(s.start),right=Math.max(left+1,x(s.end));
                brush.setColor(colors[s.kind]);
                c.drawRoundRect(left,top+inset,right,bottom-inset,Math.min((right-left)/2,a.dp(3)),a.dp(3),brush);
            }
            long now=System.currentTimeMillis();
            if(x(now)>=0&&x(now)<w){
                brush.setColor(a.light?0xffb42c3c:0xffff7883);
                brush.setStrokeWidth(a.dp(2));c.drawLine(x(now),top-3,x(now),bottom+3,brush);
                brush.setStrokeWidth(1);
            }
        }
    }
}
