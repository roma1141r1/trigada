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
        Hours h=Hours.local;
        ZoneId zone=ZoneId.systemDefault();
        if(!chart.rows.isEmpty()){
            Row r=chart.rows.get(chart.rows.size()-1);
            zone=r.job.zoneId();
            if(!id.equals(Store.id)||!today){
                h=r.job.hours();
                long limit=Shift.at(day.plusDays(1),0,zone);
                for(Mark m:r.job.marks)if(m.at<limit&&m.cycle!=null)h=Hours.of(m.cycle);
            }
        }
        DayLine model=new DayLine(chart,h,zone);
        if(chart.nightBusy>0)a.text(list,Lang.t("Ночные работы")+"  ·  "+Timeline.time(chart.nightBusy),14,a.green,true);
        Track track=new Track(model);
        list.addView(track,-1,a.dp(72));
        a.text(list,Lang.english?"Tap an interval or a row for details":"Нажмите на участок шкалы или строку",13,a.gray,false);
        if(chart.partial)a.text(list,Lang.t("Серым отмечены старые интервалы без точной истории пауз. В итог они не включены."),13,a.gray,false);
        if(chart.rows.isEmpty()&&chart.nights.isEmpty())a.text(list,Lang.english?"No jobs recorded":"Записей о работе нет",15,a.gray,false);
        for(DayLine.Part part:model.parts){
            if(part.kind==DayLine.EMPTY)continue;
            a.space(list,5);
            LinearLayout card=a.box(list,false,10);
            card.setBackground(a.bg(a.light?0xffffffff:0xff101717,12));
            LinearLayout row=line(card);
            a.text(row,"●  ",15,color(part),true);
            weight(a.text(row,range(part,zone),14,a.gray,false));
            TextView duration=a.text(row,Timeline.time(part.end-part.start),14,color(part),true);
            duration.setTypeface(Typeface.MONOSPACE);
            a.text(card,caption(part),16,a.ink,true);
            card.setOnClickListener(v->open(part,model.zone));
        }
        a.space(list,20);
    }

    int color(DayLine.Part p){
        if(p.kind==DayLine.EMPTY)return a.light?0xffdce4e5:0xff273033;
        if(p.kind==DayLine.NIGHT)return a.light?0xff555aac:0xff9fa6ff;
        if(p.kind!=WORK)return colors[p.kind];
        if(p.jobs.size()>1)return colors[EXTRA];
        String name=p.jobs.get(0).job.title;
        if(Trip.isTrip(name))return a.tripColor();
        if(name.equals(Briefing.TITLE))return a.light?0xffa42c71:0xffff89bd;
        if(name.equals(IdleRules.DEFAULT))return a.light?0xff48727c:0xff95bbbf;
        return colors[WORK];
    }
    String caption(DayLine.Part p){
        if(p.kind==DayLine.EMPTY)return Lang.english?"No activity":"Нет записей";
        if(p.jobs.isEmpty())return (p.kind==COFFEE?"☕  ":p.kind==LUNCH?"🍽  ":"")+Lang.t(Timeline.names[p.kind]);
        String prefix=p.kind==WORK?"":(p.kind==DayLine.NIGHT?Lang.t("Ночная работа"):Lang.t(Timeline.names[p.kind]))+" · ";
        if(p.jobs.size()>1)prefix+=(Lang.english?"Simultaneous":"Одновременно")+" ×"+p.jobs.size()+"\n";
        StringJoiner lines=new StringJoiner("\n");
        for(Row r:p.jobs)lines.add(WorkIcon.label(r.job));
        return prefix+lines.toString();
    }
    String timeAt(long t,ZoneId z){return hm.format(Instant.ofEpochMilli(t).atZone(z));}
    String range(DayLine.Part p,ZoneId z){return timeAt(p.start,z).substring(0,5)+" – "+timeAt(p.end,z).substring(0,5);}
    void open(DayLine.Part p,ZoneId z){
        String label=timeAt(p.start,z)+" – "+timeAt(p.end,z);
        AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(label).setNegativeButton(Lang.t("Закрыть"),null);
        if(p.jobs.size()>1){
            String[] items=new String[p.jobs.size()];
            for(int i=0;i<items.length;i++)items[i]=WorkIcon.label(p.jobs.get(i).job);
            b.setItems(items,(d,i)->details(p.jobs.get(i)));
        }else{
            b.setMessage(caption(p)+"\n"+Timeline.time(p.end-p.start));
            if(!p.jobs.isEmpty())b.setPositiveButton(Lang.english?"Job details":"Вся работа",(d,i)->details(p.jobs.get(0)));
        }
        b.show();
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
        final DayLine model;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        DayLine.Part picked;
        Track(DayLine model){
            super(a);this.model=model;setClickable(true);
            setContentDescription((Lang.english?"Shift timeline ":"Шкала смены ")+timeAt(model.from,model.zone)+" – "+timeAt(model.to,model.zone));
        }
        float x(long t){return getWidth()*(float)(t-model.from)/(model.to-model.from);}
        protected void onDraw(Canvas c){
            super.onDraw(c);
            int w=getWidth(),top=a.dp(24),bottom=a.dp(61);
            paint.setTextSize(a.dp(12));paint.setColor(a.gray);
            int steps=w<a.dp(300)?3:(model.to-model.from==36000000L?5:4);
            for(int i=0;i<=steps;i++){
                long t=model.from+(model.to-model.from)*i/steps;
                if(i>0&&i<steps)t=Math.round(t/60000.0)*60000L;
                paint.setTextAlign(i==0?Paint.Align.LEFT:i==steps?Paint.Align.RIGHT:Paint.Align.CENTER);
                c.drawText(timeAt(t,model.zone).substring(0,5),x(t),a.dp(16),paint);
            }
            paint.setTextAlign(Paint.Align.CENTER);
            for(DayLine.Part p:model.parts){
                float l=x(p.start),r=x(p.end),gap=Math.min(a.dp(1),(r-l)/6f);
                paint.setColor(color(p));
                c.drawRoundRect(l+gap,top,r-gap,bottom,a.dp(4),a.dp(4),paint);
                String symbol=p.kind==COFFEE?"☕":p.kind==LUNCH?"🍽":p.kind==PAUSE?"Ⅱ":p.kind==DayLine.EMPTY?"":p.jobs.size()>1?"×"+p.jobs.size():p.jobs.size()==1?WorkIcon.icon(p.jobs.get(0).job.title):"?";
                paint.setColor(a.light?a.white:a.black);
                paint.setTextSize(a.dp(14));
                if(paint.measureText(symbol)+a.dp(2)<r-l)c.drawText(symbol,(l+r)/2,a.dp(48),paint);
            }
            long now=System.currentTimeMillis();
            if(now>=model.from&&now<model.to){
                paint.setColor(a.ink);paint.setStrokeWidth(a.dp(2));
                c.drawLine(x(now),top,x(now),bottom,paint);
                c.drawCircle(x(now),bottom+a.dp(3),a.dp(3),paint);
            }
        }
        public boolean onTouchEvent(MotionEvent e){
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN)
                picked=model.at(model.from+(long)(Math.min(0.999999f,Math.max(0,e.getX()/Math.max(1,getWidth())))*(model.to-model.from)));
            return super.onTouchEvent(e);
        }
        public boolean performClick(){
            super.performClick();
            if(picked!=null)open(picked,model.zone);
            else if(!model.parts.isEmpty())open(model.parts.get(0),model.zone);
            picked=null;return true;
        }
    }
}
