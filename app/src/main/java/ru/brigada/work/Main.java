package ru.brigada.work;
import android.app.Activity;
import android.app.AlertDialog;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import java.util.*;
import java.text.SimpleDateFormat;
import static ru.brigada.work.Wire.*;

public class Main extends Screen {
    LinearLayout body,team,log,ongoing;
    TextView name,state,radio,head,shift,alerts;
    long lastMinute=-1;
    EditText job;
    AlertDialog addDialog;
    Button action;
    LinearLayout free;
    TextView remaining,upgrade,coffeeBar;
    long shownDeadline;
    ImageButton microphone;
    String voiceDraft;
    static final int SPEAK=134;
    Handler h=new Handler(Looper.getMainLooper());
    String selected;
    int version=-1,limit=30;
    boolean ready;
    DayChart chart;
    void openChart(){
        if(chart==null||!chart.dialog.isShowing()){
            chart=new DayChart(this,selected);
            chart.dialog.setOnDismissListener(d->chart=null);
        }
    }
    protected void onDestroy(){
        if(chart!=null)chart.dialog.dismiss();
        super.onDestroy();
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        if(!Gate.enter&&!Session.valid(this)){lock();return;}
        Gate.enter=false;
        try{Store.init(this);}catch(Exception e){toast(Lang.t("Не удалось прочитать журнал"));finish();return;}
        getWindow().setDecorFitsSystemWindows(false);
        LinearLayout root=box(null,false,0);root.setBackgroundColor(canvas);
        root.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);return w;
        });
        setContentView(root);
        getWindow().getInsetsController().setSystemBarsAppearance(light?24:0,24);
        LinearLayout top=box(root,true,0);top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(16),dp(4),dp(8),0);
        ImageView logo=new ImageView(this);
        logo.setImageResource(R.drawable.mark);
        logo.setContentDescription(Lang.t("Тригада"));
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams logoSize=new LinearLayout.LayoutParams(dp(27),dp(36));
        logoSize.setMarginEnd(dp(8));top.addView(logo,logoSize);
        TextView teamName=text(top,Store.me.team,23,ink,true);
        teamName.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        teamName.setAutoSizeTextTypeUniformWithConfiguration(14,23,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        TextView graph=text(top,Lang.t("Диаграмма"),15,green,true);
        graph.setGravity(Gravity.CENTER);graph.setMinHeight(dp(48));graph.setOnClickListener(v->openChart());
        ImageButton gear=new ImageButton(this);gear.setImageResource(R.drawable.gear);
        gear.setColorFilter(ink);gear.setBackgroundColor(canvas);gear.setContentDescription(Lang.t("Настройки"));
        gear.setOnClickListener(v->preferences());top.addView(gear,dp(48),dp(48));
        coffeeBar=text(root,"",19,white,true);
        coffeeBar.setBackgroundColor(0xffba1524);
        coffeeBar.setGravity(Gravity.CENTER);
        coffeeBar.setPadding(dp(10),dp(9),dp(10),dp(9));
        coffeeBar.setVisibility(View.GONE);
        ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=box(null,false,0);scroll.addView(body);body.setPadding(dp(16),0,dp(16),dp(16));
        name=text(body,"",15,gray,true);
        state=text(body,"",19,ink,true);
        shift=text(body,"",14,gray,false);
        upgrade=text(body,"",14,green,true);upgrade.setVisibility(View.GONE);
        upgrade.setOnClickListener(v->updateOptions());
        free=box(body,false,10);free.setBackground(bg(soft,14));free.setVisibility(View.GONE);
        text(free,Lang.t("Чем занят?"),18,ink,true);
        remaining=text(free,"",14,ink,false);
        LinearLayout first=box(free,true,0),second=box(free,true,0);
        compact(first,Lang.t("Проебываюсь"),()->chooseIdle("Проебываюсь"),true);
        first.addView(new View(this),dp(6),1);
        compact(first,Lang.t("Пью кофе"),()->chooseIdle("Пью кофе"),true);
        compact(second,Lang.t("Отдыхаю"),()->chooseIdle("Отдыхаю"),true);
        second.addView(new View(this),dp(6),1);
        compact(second,Lang.t("Свой вариант"),this::ownIdle,true);
        text(free,Lang.t("Запись увидят коллеги в журнале."),12,gray,false);
        ongoing=box(body,false,0);
        LinearLayout bottom=box(root,true,0);bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(dp(14),dp(5),dp(14),dp(7));
        radio=text(bottom,"",12,gray,false);radio.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        radio.setOnClickListener(v->radioSettings());
        microphone=mic(bottom);
        action=compact(bottom,Lang.t("＋ Работа"),this::add,false);
        action.setLayoutParams(new LinearLayout.LayoutParams(dp(122),dp(46)));
        action.setBackground(bg(green,12));action.setTextColor(light?white:black);
        alerts=new TextView(this);
                space(body,20);text(body,Lang.t("Сотрудники"),21,ink,true);
        text(body,Lang.t("Нажмите на имя, чтобы открыть журнал"),13,gray,false);
        team=box(body,false,0);space(body,16);
        head=text(body,"",20,ink,true);log=box(body,false,0);
        selected=Store.id;ready=true;
        shift.setOnClickListener(v->rotationSettings());
    }
    Button compact(LinearLayout line,String label,Runnable run,boolean warn){
        Button b=button(line,label,run);b.setTextSize(14);b.setPadding(dp(4),0,dp(4),0);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setSingleLine();
        b.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        android.graphics.drawable.InsetDrawable face=new android.graphics.drawable.InsetDrawable(bg(warn?warm:soft,10),0,dp(5),0,dp(5));
        b.setBackground(face);b.setTextColor(warn?orange:green);
        line.removeView(b);line.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
        return b;
    }
    void preferences(){
        LinearLayout panel=box(null,false,18);
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        AlertDialog a=new AlertDialog.Builder(this).setTitle(Lang.t("Настройки")).setView(scroll)
            .setNeutralButton(Lang.t("Выйти"),(dialog,which)->lock())
            .setNegativeButton(Lang.t("Закрыть"),null).create();
        button(panel,Language.caption(),()->{a.dismiss();Language.pick(this);});
        text(panel,Lang.t("Тема"),15,gray,true);
        LinearLayout choices=box(panel,true,0);
        for(boolean day:new boolean[]{true,false}){
            Button b=compact(choices,(day==light?"✓  ":"")+(day?Lang.t("Светлая"):Lang.t("Тёмная")),()->{
                if(light==day)return;
                Store.pref.edit().putBoolean("light",day).apply();
                a.dismiss();recreate();
            },false);
            if(day==light){b.setBackground(bg(green,12));b.setTextColor(light?white:black);}
            if(day)choices.addView(new View(this),dp(8),1);
        }
        space(panel,14);
        option(panel,Lang.t("Профиль"),Store.me.name,()->{a.dismiss();profile();});
        if(Store.pref.contains("admin"))option(panel,Lang.t("Восстановить пароли"),Lang.t("Личный и пароль бригады"),()->{a.dismiss();adminAccess.resetBoth();});
        option(panel,Lang.t("Моя вахта"),Roster.info(this),()->{a.dismiss();rotationSettings();});
        option(panel,ScheduleDialog.label(),ScheduleDialog.summary(),()->{a.dismiss();ScheduleDialog.show(this);});
        option(panel,Lang.t("Смена и напоминания"),alerts.getText().toString().replace("  ›",""),()->{a.dismiss();alertSettings();});
        option(panel,Lang.t("Счётчик на значке"),Lang.t("Только работы с запущенным таймером"),()->{a.dismiss();badgeOptions();});
        option(panel,Lang.t("Обновление по Bluetooth"),Lang.t("Тригада 0.33 · передача APK"),()->{a.dismiss();updateOptions();});
        option(panel,Lang.t("Разрешения"),Setup.summary(this),()->{a.dismiss();startActivity(new Intent(this,Setup.class));});
        option(panel,Lang.t("Работа в фоне"),!Roster.working(this)?Lang.t("Отключена на межвахте"):Duty.instance==null?Lang.t("Проверить службу"):Lang.t("Служба запущена"),()->{a.dismiss();backgroundInfo();});
        option(panel,"Bluetooth",Exchange.hours(this),()->{a.dismiss();radioSettings();});
        a.show();
    }
    void option(LinearLayout panel,String title,String detail,Runnable run){
        LinearLayout entry=box(panel,false,6);
        text(entry,title+"  ›",16,ink,true);text(entry,detail,13,gray,false);
        entry.setOnClickListener(v->run.run());
    }
    void badgeOptions(){
        android.appwidget.AppWidgetManager widgets=android.appwidget.AppWidgetManager.getInstance(this);
        AlertDialog.Builder prompt=new AlertDialog.Builder(this).setTitle(Lang.t("Счётчик работ"))
            .setMessage(Lang.t("На значке учитываются только ваши работающие таймеры. При паузе и завершении число уменьшается.\n\nЕсли рабочий стол показывает точку, включите числовые индикаторы или добавьте виджет «Тригада» 1×1."))
            .setNegativeButton(Lang.t("Закрыть"),null)
            .setNeutralButton(Lang.t("Уведомления"),(d,i)->systemPage(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName())));
        if(widgets!=null&&widgets.isRequestPinAppWidgetSupported())prompt.setPositiveButton(Lang.t("Виджет"),(d,i)->{
            try{if(!widgets.requestPinAppWidget(new ComponentName(this,CountWidget.class),null,null))toast(Lang.t("Добавьте виджет вручную"));}
            catch(Exception e){toast(Lang.t("Добавьте виджет вручную"));}
        });
        prompt.show();
    }
    void rotationSettings(){
        Rotation r=Roster.get(this);
        java.time.LocalDate[] anchor={java.time.LocalDate.ofEpochDay(r.anchor)};
        LinearLayout panel=box(null,false,18);
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        text(panel,Lang.t("Первый рабочий день"),14,gray,false);
        Button dateButton=button(panel,Rotation.FORMAT.format(anchor[0]),()->{});
        CheckBox months=new CheckBox(this);months.setTextColor(ink);
        months.setText(Lang.t("Месяц работы / месяц отдыха"));months.setChecked(r.monthly());panel.addView(months);
        TextView preview=text(panel,"",14,green,false);
        LinearLayout days=box(panel,false,0);
        Runnable update=()->{
            days.setVisibility(months.isChecked()?View.GONE:View.VISIBLE);
            preview.setVisibility(months.isChecked()?View.VISIBLE:View.GONE);
            java.time.LocalDate a=anchor[0],b=a.plusMonths(1),c=a.plusMonths(2);
            preview.setText(Lang.t("Вахта по ")+Rotation.FORMAT.format(b.minusDays(1))+Lang.t(" включительно · ")+(b.toEpochDay()-a.toEpochDay())+Lang.t(" дн.\nОтдых с ")+Rotation.FORMAT.format(b)+" · "+(c.toEpochDay()-b.toEpochDay())+Lang.t(" дн.\nСледующий выход ")+Rotation.FORMAT.format(c));
        };
        months.setOnCheckedChangeListener((v,checked)->update.run());update.run();
        dateButton.setOnClickListener(v->{
            java.time.LocalDate d=anchor[0];
            new android.app.DatePickerDialog(this,(picker,y,m,day)->{
                anchor[0]=java.time.LocalDate.of(y,m+1,day);dateButton.setText(Rotation.FORMAT.format(anchor[0]));update.run();
            },d.getYear(),d.getMonthValue()-1,d.getDayOfMonth()).show();
        });
        space(days,12);text(days,Lang.t("Рабочих дней подряд"),14,gray,false);
        EditText on=input(days,"30",3);on.setInputType(2);on.setText(r.monthly()?"30":""+r.work);
        text(days,Lang.t("Дней отдыха подряд"),14,gray,false);
        EditText off=input(days,"30",3);off.setInputType(2);off.setText(r.monthly()?"30":""+r.rest);
        text(panel,Lang.t("График действует на этом телефоне. На межвахте обмен выключен. Автозапуск в ")+(Exchange.admin(this)?"00:00":Hours.fmt(Math.max(0,Hours.local.start-10)))+Lang.t(" первого рабочего дня."),14,gray,false);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(Lang.t("Моя вахта")).setView(scroll)
            .setNegativeButton(Lang.t("Отмена"),null).setPositiveButton(Lang.t("Сохранить"),null).create();
        dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{
            try{
                Rotation next=months.isChecked()?new Rotation(anchor[0].toEpochDay(),0,0):new Rotation(anchor[0].toEpochDay(),Integer.parseInt(val(on)),Integer.parseInt(val(off)));
                Store.rotation(next.withHours(Hours.local));
                dialog.dismiss();Exchange.schedule(this);updateAlerts();refresh();
                toast(Roster.info(this));
            }catch(IllegalArgumentException e){toast(Lang.t("Укажите от 1 до 366 дней"));}
            catch(Exception e){toast(Lang.t("Не удалось применить график"));}
        });
    }
    void systemPage(Intent intent){
        try{startActivity(intent);}
        catch(Exception e){toast(Lang.t("Откройте настройки батареи приложения «Тригада»"));}
    }
    void backgroundInfo(){
        Exchange.schedule(this);
        boolean restricted=getSystemService(android.app.ActivityManager.class).isBackgroundRestricted();
        boolean exempt=getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        String battery=restricted?Lang.t("Фоновая работа ограничена"):exempt?Lang.t("Без оптимизации батареи"):Lang.t("Оптимизация батареи активна");
        String info=(!Roster.working(this)?Lang.t("Служба выключена на межвахте"):Duty.instance==null?Lang.t("Запуск службы"):Lang.t("Служба работает"))+"\n"+battery+
            Lang.t("\nУведомления · ")+(Reminders.allowed(this)?Lang.t("включены"):Lang.t("отключены"))+
            Lang.t("\nТочные будильники · ")+(Reminders.precise(this)?Lang.t("разрешены"):Lang.t("нет доступа"))+
            Lang.t("\n\nСлужба работает только на рабочей вахте. Обмен · ")+Exchange.hours(this)+Lang.t(".\n\nВ настройках приложения разрешите работу в фоне и автозапуск, если он доступен. После принудительной остановки откройте «Тригаду» вручную.");
        new AlertDialog.Builder(this).setTitle(Lang.t("Работа в фоне")).setMessage(info)
            .setPositiveButton(Lang.t("Приложение"),(d,i)->systemPage(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))))
            .setNeutralButton(Lang.t("Батарея"),(d,i)->systemPage(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)))
            .setNegativeButton(Lang.t("Назад"),null).show();
    }
    void updateOptions(){
        boolean owner=Store.me.pub.equals(Store.rootText)&&Store.pref.contains("admin");
        boolean pending=Updates.ready(this).isFile();
        String hint=owner?Lang.t("Сотрудники с приложением «Тригада Выезд» от версии 0.28 автоматически получат более новую версию с этого телефона при обмене. Для первой установки отправьте APK через меню «Поделиться»."):Lang.t("При встрече с администратором новая версия скачивается автоматически. Установку подтверждаете вы.");
        AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(Lang.t("Тригада 0.33"))
            .setMessage(hint+"\n\n"+(pending?Lang.t("Обновление готово к установке"):Updates.state))
            .setNegativeButton(Lang.t("Закрыть"),null);
        if(pending)d.setPositiveButton(Lang.t("Установить"),(x,i)->startActivity(new Intent(this,Install.class)));
        if(owner)d.setNeutralButton(Lang.t("Поделиться APK"),(x,i)->{
            Intent send=new Intent(Intent.ACTION_SEND).setType(ApkProvider.MIME)
                .putExtra(Intent.EXTRA_STREAM,ApkProvider.OWN).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("Trigada.apk",ApkProvider.OWN));
            systemPage(Intent.createChooser(send,Lang.t("Передать Тригаду")));
        });
        d.show();
    }
    void chooseIdle(String title){
        try{
            if(!Idle.choose(this,title))toast(Lang.t("Статус уже изменился"));
            refresh();
        }catch(Exception e){toast(Lang.t("Не удалось сохранить занятие"));}
    }
    void ownIdle(){
        LinearLayout l=box(null,false,18);
        EditText title=input(l,Lang.t("Чем занят?"),160);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(Lang.t("Свой вариант")).setView(l)
            .setNegativeButton(Lang.t("Отмена"),null).setPositiveButton(Lang.t("Начать"),null).create();
        d.show();d.getButton(-1).setOnClickListener(v->{
            if(val(title).isEmpty()){title.setError(Lang.t("Введите занятие"));return;}
            d.dismiss();chooseIdle(val(title));
        });
    }
    void showIdle(){
        long deadline=Idle.due;
        boolean visible=deadline>0&&Exchange.due(this)&&Shift.now()%2==1;
        free.setVisibility(visible?View.VISIBLE:View.GONE);
        if(visible){
            long seconds=Math.max(0,(deadline-System.currentTimeMillis()+999)/1000);
            remaining.setText(String.format(Locale.ROOT,Lang.t("Через %d:%02d начнётся «Планирование рабочего времени»"),seconds/60,seconds%60));
            if(shownDeadline!=deadline)((ScrollView)body.getParent()).scrollTo(0,0);
        }
        shownDeadline=deadline;
        String update=Updates.state;
        if(update.isEmpty()&&Updates.ready(this).isFile())update=Lang.t("Доступно обновление · установить");
        upgrade.setVisibility(update.isEmpty()?View.GONE:View.VISIBLE);
        upgrade.setText(update);
    }
    void radioSettings(){
        if(!Roster.working(this)){rotationSettings();return;}
        if(!Exchange.allowed(this)){
            if(shouldShowRequestPermissionRationale(Exchange.permissions[0]))requestPermissions(Exchange.permissions,41);
            else startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));
        }else if(!Exchange.bluetooth(this))startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
        else if(!Reminders.precise(this))settings();
        else {Exchange.schedule(this);toast(Exchange.hours(this));}
    }
    ImageButton mic(LinearLayout row){
        ImageButton b=new ImageButton(this);
        b.setImageResource(R.drawable.microphone);b.setColorFilter(green);
        b.setContentDescription(Lang.t("Продиктовать название работы"));
        b.setBackground(bg(soft,14));b.setOnClickListener(v->dictate());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(46),dp(46));
        lp.setMargins(dp(6),0,dp(6),0);row.addView(b,lp);return b;
    }
    void dictate(){
        if(locked)return;
        Intent speech=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,Lang.english?"en-US":"ru-RU")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,Lang.t("Назовите работу"))
            .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS,3)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
        try{startActivityForResult(speech,SPEAK);}
        catch(Exception e){
            if(addDialog==null||!addDialog.isShowing())add();
            toast(Lang.t("Распознавание речи недоступно. Используйте клавиатуру."));
        }
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(DriveSync.result(this,code,result,data))return;
        if(code!=SPEAK||result!=RESULT_OK)return;
        voiceDraft=VoiceTitle.pick(data==null?null:data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS));
    }
    protected void onPostResume(){
        super.onPostResume();
        String value=voiceDraft;voiceDraft=null;
        if(value==null||!ready||locked||isFinishing())return;
        if(value.isEmpty()){toast(Lang.t("Не удалось разобрать название. Попробуйте ещё раз."));return;}
        if(addDialog==null||!addDialog.isShowing())add();
        job.setText(value);job.setSelection(job.length());
    }
    void participants(LinearLayout panel,Map<String,String> selected,Person owner){
        String author=owner.id.equals(Store.id)?Lang.t("я"):owner.name;
        space(panel,8);
        TextView summary=text(panel,"",14,ink,false);
        Runnable show=()->summary.setText(selected.isEmpty()?Lang.t("Участники · ")+author:Lang.t("Участники (")+(1+selected.size())+") · "+author+", "+String.join(", ",selected.values()));
        show.run();
        Button pick=button(panel,Lang.t("Выбрать участников"),()->{
            Map<String,String> people=Store.colleagues();
            for(Map.Entry<String,String> e:selected.entrySet())people.putIfAbsent(e.getKey(),e.getValue());
            people.remove(owner.id);
            if(!owner.id.equals(Store.id))people.put(Store.id,Store.me.name);
            if(people.isEmpty()){
                new AlertDialog.Builder(this).setTitle(Lang.t("Пока только вы"))
                    .setMessage(Lang.t("Коллеги появятся после обмена по Bluetooth. Администратор также видит зарегистрированных сотрудников."))
                    .setPositiveButton(Lang.t("Понятно"),null).show();return;
            }
            List<String> ids=new ArrayList<>(people.keySet());
            ids.sort((x,y)->people.get(x).compareToIgnoreCase(people.get(y)));
            String[] labels=new String[ids.size()];boolean[] flags=new boolean[ids.size()];
            for(int i=0;i<ids.size();i++){
                Person person=Shared.involved(Store.book,ids.get(i));
                labels[i]=(person==null?"👤":WorkIcon.badge(person,System.currentTimeMillis()))+"  "+people.get(ids.get(i));flags[i]=selected.containsKey(ids.get(i));
            }
            new AlertDialog.Builder(this).setTitle(Lang.t("Участники · автор ")+author)
                .setMultiChoiceItems(labels,flags,(d,i,on)->flags[i]=on)
                .setNegativeButton(Lang.t("Отмена"),null).setPositiveButton(Lang.t("Готово"),(d,n)->{
                    selected.clear();
                    for(int i=0;i<ids.size();i++)if(flags[i])selected.put(ids.get(i),people.get(ids.get(i)));
                    show.run();
                }).show();
        });
        pick.setBackground(bg(soft,12));pick.setTextColor(green);
    }
    ScrollView form(LinearLayout l){
        ScrollView scroll=new ScrollView(this);scroll.addView(l);return scroll;
    }
    void editJob(Person owner,Job j,int number){
        LinearLayout l=box(null,false,18);
        text(l,Lang.t("Название работы"),14,gray,false);
        EditText title=input(l,Lang.t("Название"),160);
        title.setText(Lang.title(j.title));title.setSelection(title.length());
        Map<String,String> chosen=new LinkedHashMap<>(j.crew);
        participants(l,chosen,owner);
        text(l,Lang.t("Время начала, паузы и длительность сохранятся."),13,gray,false);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(Lang.t("Редактировать работу")).setView(form(l))
            .setNegativeButton(Lang.t("Отмена"),null).setPositiveButton(Lang.t("Сохранить"),null).show();
        dlg.getButton(-1).setOnClickListener(v->{
            String value=title.getText().toString().trim();
            if(value.isEmpty()){title.setError(Lang.t("Укажите работу"));return;}
            try{
                Store.editJob(owner.id,number,j,value.equals(Lang.title(j.title))?j.title:value,chosen);
                dlg.dismiss();refresh();
            }catch(Exception e){dlg.dismiss();refresh();toast(Lang.t("Проверьте состав и название работы. Откройте запись заново."));}
        });
    }
    void add(){
        boolean onlyPast=!Roster.working(this);
        LinearLayout l=box(null,false,18);
        CheckBox trip=new CheckBox(this);
        trip.setText(Lang.t(Trip.LABEL));trip.setTextColor(tripColor());trip.setMinHeight(dp(46));
        l.addView(trip);
        EditText number=input(l,Lang.t("Номер куста, например 125Б"),20);
        number.setVisibility(View.GONE);number.setSingleLine();
        number.setTextColor(tripColor());
        LinearLayout field=box(l,true,0);field.setGravity(Gravity.CENTER_VERTICAL);
        job=input(field,Lang.t("Ремонт насоса ГРП"),160);
        job.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));mic(field);
        trip.setOnCheckedChangeListener((view,on)->{
            number.setVisibility(on?View.VISIBLE:View.GONE);
            job.setHint(on?Lang.t("Комментарий (необязательно)"):Lang.t("Ремонт насоса ГРП"));
            if(on)number.requestFocus();else job.requestFocus();
        });
        PastForm past=new PastForm(this,l,onlyPast);
        LinearLayout live=box(l,false,0);
        int phase=Shift.now();boolean auto=phase%2==0&&!Shift.coffee(phase);
        CheckBox night=new CheckBox(this);
        if(Shift.night(phase)){
            night.setText(Lang.t("Работать ночью"));night.setTextColor(ink);live.addView(night);
            text(live,(Lang.english?"Otherwise the next shift starts at ":"Без галочки таймер стартует в следующую смену в ")+Hours.fmt(Hours.local.start),14,gray,false);
        }else if(auto)text(live,Lang.t("Таймер запустится в рабочее время."),14,gray,false);
        Map<String,String> chosen=new LinkedHashMap<>();
        participants(l,chosen,Store.book.get(Store.id));
        addDialog=new AlertDialog.Builder(this).setTitle(Lang.t("Новая работа")).setView(form(l))
            .setNegativeButton(Lang.t("Отмена"),null).setPositiveButton(auto?Lang.t("Добавить"):Lang.t("Начать"),null).create();
        addDialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        addDialog.show();job.requestFocus();
        Runnable mode=()->{
            boolean manual=past.manual.isChecked();
            live.setVisibility(manual?View.GONE:View.VISIBLE);
            past.panel.setVisibility(manual?View.VISIBLE:View.GONE);
            addDialog.getButton(-1).setText(manual?Lang.t("Сохранить"):auto&&!night.isChecked()?Lang.t("Добавить"):Lang.t("Начать"));
            if(manual)past.update();
        };
        past.manual.setOnCheckedChangeListener((v,on)->{
            if(on)getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(job.getWindowToken(),0);
            mode.run();
        });
        night.setOnCheckedChangeListener((v,on)->mode.run());
        mode.run();
        addDialog.getButton(-1).setOnClickListener(v->task(night.isChecked(),chosen,trip.isChecked()?number:null,past));
    }
    void alertSettings(){
        boolean on=Reminders.enabled(this);
        new AlertDialog.Builder(this).setTitle(Lang.t("Смена и напоминания"))
            .setMessage(Lang.t("Работа каждый день с 08:00 до 18:00\nКофе 10:00–10:30, 15:00–15:30 и 17:00–17:30\nОбед 12:00–13:30\n\nНачало и конец смены и кофе-таймов\nЗа 5 минут — короткая вибрация\nЗа минуту — звонок будильника\n\nРазрешите уведомления и точные будильники. Ближайший звонок будет виден в системе.").replace("08:00",Hours.fmt(Hours.local.start)).replace("18:00",Hours.fmt(Hours.local.end)))
            .setPositiveButton(on?Lang.t("Настроить"):Lang.t("Включить"),(d,i)->{
                Store.pref.edit().putBoolean("alerts",true).apply();configure();
            }).setNeutralButton(Lang.t("Отключить"),(d,i)->{
                Store.pref.edit().putBoolean("alerts",false).apply();updateAlerts();
            }).setNegativeButton(Lang.t("Закрыть"),null).show();
    }
    void configure(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},42);return;
        }
        settings();
    }
    void settings(){
        try{
            if(!Reminders.allowed(this)||Reminders.precise(this))
                startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
            else startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                android.net.Uri.parse("package:"+getPackageName())));
        }catch(Exception e){toast(Lang.t("Разрешите уведомления и будильники в настройках Android"));}
        updateAlerts();
    }
    void updateAlerts(){
        Reminders.schedule(this);
        alerts.setText((!Reminders.enabled(this)?Lang.t("Сигналы выключены"):!Reminders.allowed(this)?Lang.t("Разрешить уведомления"):!Reminders.precise(this)?Lang.t("Разрешить точные будильники"):Lang.t("Сигналы за 5 и 1 мин"))+"  ›");
    }
    void profile(){
        LinearLayout l=box(null,false,20);
        boolean admin=Store.pref.contains("admin");
        text(l,Store.me.name,19,ink,true);
        text(l,"@"+Store.me.login+(admin?Lang.t(" · Администратор"):Lang.t(" · Сотрудник")),15,green,true);
        text(l,Lang.t("ID бригады  ")+Identity.enc(hash(Store.rootText)).substring(0,12),14,gray,false);
        space(l,12);
        ScrollView profileScroll=new ScrollView(this);profileScroll.addView(l);
        AlertDialog a=new AlertDialog.Builder(this).setTitle(Store.me.team).setView(profileScroll)
            .setNegativeButton(Lang.t("Закрыть"),null).create();
        text(l,Lang.t("Табельный номер"),14,green,true);
        EditText staff=input(l,Lang.t("Например, 1234567"),20);
        staff.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        staff.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        staff.setText(Store.book.get(Store.id).staff);
        button(l,Lang.t("Сохранить номер"),()->{
            String value=val(staff);
            if(!value.matches("[0-9]{0,20}")){staff.setError(Lang.t("Введите только цифры"));return;}
            try{Store.number(value);staff.clearFocus();toast(value.isEmpty()?Lang.t("Номер удалён"):Lang.t("Номер сохранён"));}
            catch(Exception e){toast(Lang.t("Не удалось сохранить номер"));}
        });
        space(l,10);
        button(l,Lang.t("Google Диск · синхронизация"),()->{a.dismiss();DriveSync.menu(this);});
        space(l,10);
        if(admin){
            button(l,Lang.t("Логин и пароль бригады"),()->{a.dismiss();adminAccess.reveal();});space(l,8);
            button(l,Lang.t("Забыл оба пароля"),()->{a.dismiss();adminAccess.resetBoth();});space(l,8);
            if(Store.pref.getBoolean("moved27",false)){button(l,Lang.t("Подключить сотрудника"),()->{a.dismiss();Transfer.launch(this,"host");});space(l,8);}
            button(l,Lang.t("Новый сотрудник по заявке"),()->{a.dismiss();approve();});space(l,8);
        }
        boolean fast=Store.pref.contains(QuickLogin.BOX);
        button(l,fast?Lang.t("Отключить вход по отпечатку"):Lang.t("Включить вход по отпечатку"),()->{
            if(fast){
                QuickLogin.disable(Store.pref);a.dismiss();toast(Lang.t("Вход по отпечатку отключён"));
            }else if(!QuickLogin.available(this)){
                toast(Lang.t("Настройте отпечаток пальца в настройках телефона"));
            }else new AlertDialog.Builder(this).setTitle(Lang.t("Подключить отпечаток?"))
                .setMessage(Lang.t("Для подключения войдите ещё раз по личному паролю."))
                .setNegativeButton(Lang.t("Отмена"),null).setPositiveButton(Lang.t("Продолжить"),(d,w)->{
                    Store.pref.edit().remove(QuickLogin.ASKED).apply();a.dismiss();lock();
                }).show();
        });
        space(l,8);button(l,Lang.t("Выйти"),()->{a.dismiss();lock();});a.show();
    }
    void approve(){
        LinearLayout l=box(null,false,18);
        EditText req=input(l,Lang.t("Вставьте заявку сотрудника"),1200);
        req.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        TextView info=text(l,Lang.t("Перед подтверждением сверьте ФИО и код заявки с сотрудником."),15,gray,false);
        EditText pass=password(l,Lang.t("Пароль бригады"));
        showPasswords(l,pass);
        AlertDialog a=new AlertDialog.Builder(this).setTitle(Lang.t("Добавление в ")+Store.me.team).setView(l)
            .setPositiveButton(Lang.t("Проверить"),null).setNegativeButton(Lang.t("Отмена"),null).create();
        a.show();Button ok=a.getButton(-1);
        ok.setOnClickListener(v->{
            try{
                Identity.Member m=new Identity.Member(val(req));
                check(m.team.equals(Store.me.team));
                info.setText(m.name+" · @"+m.login+Lang.t("\nСверьте код  ")+Identity.enc(hash(m.req)).substring(0,12));
                req.setVisibility(View.GONE);ok.setText(Lang.t("Подтвердить"));
                ok.setOnClickListener(w->{
                    String pw=pass.getText().toString();ok.setEnabled(false);
                    new Thread(()->{
                        try{
                            String token=Accounts.issue(this,m,pw);
                            runOnUiThread(()->{
                                if(isFinishing()||locked)return;
                                a.dismiss();copy(token);
                                new AlertDialog.Builder(this).setTitle(Lang.t("Доступ выдан"))
                                    .setMessage(Lang.t("Ответ скопирован. Передайте его сотруднику. Для проверки сверьте ID бригады ")+Identity.enc(hash(Store.rootText)).substring(0,12))
                                    .setPositiveButton(Lang.t("Скопировать ещё раз"),(d,i)->copy(token)).setNegativeButton(Lang.t("Готово"),null).show();
                            });
                        }catch(Exception e){runOnUiThread(()->{
                            ok.setEnabled(true);toast(e instanceof IllegalArgumentException?e.getMessage():Lang.t("Проверьте пароль бригады"));
                        });}
                    }).start();
                });
            }catch(Exception e){toast(Lang.t("Проверьте заявку и название бригады"));}
        });
    }
    boolean locked;
    void lock(){
        locked=true;Gate.enter=false;Session.clear(this);
        startActivity(new Intent(this,Gate.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK|Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }
    boolean away;
    void coffee(long end,Runnable yes,Runnable later){
        TextView question=new TextView(this);
        question.setText(Lang.t("Ты точно хочешь ебашить в кофе-тайм?"));
        question.setTextSize(23);question.setTypeface(Typeface.DEFAULT_BOLD);
        question.setTextColor(0xffff5454);question.setPadding(dp(24),dp(22),dp(24),dp(8));
        android.animation.ObjectAnimator blink=android.animation.ObjectAnimator.ofFloat(question,"alpha",1f,0.42f);
        blink.setDuration(750);blink.setRepeatCount(7);blink.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        LinearLayout choices=box(null,false,18);
        text(choices,Lang.t("Можно начать сейчас или сразу после кофе-тайма в ")+date(end).substring(6)+".",15,ink,false);
        space(choices,12);
        Button plan=button(choices,Lang.t("Запланировать после"),()->{});
        AlertDialog dialog=new AlertDialog.Builder(this).setCustomTitle(question)
            .setView(form(choices))
            .setNegativeButton(Lang.t("Пью кофе"),null).setPositiveButton(Lang.t("Да, работаю"),(d,i)->yes.run()).create();
        plan.setOnClickListener(v->{
            dialog.dismiss();
            if(System.currentTimeMillis()>=end){toast(Lang.t("Кофе-тайм закончился. Нажмите ещё раз."));refresh();return;}
            later.run();
        });
        dialog.setOnDismissListener(d->blink.cancel());dialog.show();blink.start();
    }
    void task(boolean night,Map<String,String> chosen,EditText number,PastForm past){
        if(Store.group.isEmpty()){profile();return;}
        String details=job.getText().toString().trim();
        if(number!=null&&!Trip.valid(val(number))){
            number.setError(Lang.t("Укажите номер куста, например 125, 125Б или 125/2"));number.requestFocus();return;
        }
        String title=number==null?details:Trip.title(val(number),details);
        if(title.length()>160){job.setError(Lang.t("Сократите комментарий на ")+(title.length()-160)+Lang.t(" симв."));return;}
        if(title.isEmpty()){job.setError(Lang.t("Укажите работу"));return;}
        if(past.manual.isChecked()){
            String error=past.update();
            if(error!=null){toast(error);return;}
            try{
                long total=Store.pastJob(title,past.at(0),past.at(1),past.subtract.isChecked(),past.zone,chosen);
                addDialog.dismiss();selected=Store.id;limit=30;refresh();
                toast(Lang.t("Сохранено")+" · "+Timeline.time(total));
                head.post(()->head.requestRectangleOnScreen(new android.graphics.Rect(0,0,head.getWidth(),dp(230))));
            }catch(Exception e){toast(Lang.t("Не удалось сохранить работу"));}
            return;
        }
        long end=Shift.coffeeEnd(System.currentTimeMillis(),java.time.ZoneId.systemDefault());
        if(end>0)coffee(end,()->begin(title,true,false,chosen),()->{
            try{
                Store.planCoffee(title,end,chosen);
                addDialog.dismiss();selected=Store.id;limit=30;refresh();
                ((ScrollView)body.getParent()).scrollTo(0,0);
                toast(Lang.t("Начало в ")+date(end).substring(6));
            }catch(Exception e){toast(Lang.t("Не удалось запланировать работу"));}
        });
        else begin(title,false,night,chosen);
    }
    void begin(String title,boolean coffee,boolean night,Map<String,String> chosen){
        try{
            Store.startJob(title,coffee,night,chosen);
            addDialog.dismiss();selected=Store.id;limit=30;refresh();
            ((ScrollView)body.getParent()).scrollTo(0,0);
        }catch(Exception e){toast(Lang.t("Не удалось сохранить работу"));}
    }
    String status(Job j){
        long t=System.currentTimeMillis();
        if(j.end==0&&t<j.begin)return Lang.t("Запланировано");
        if(!j.paused(t)&&Shift.night(j.hours().phase(t,j.zoneId())))return Lang.t("Ночная работа");
        return j.off(t)?Lang.t("Межвахта"):j.manualSince!=0?Lang.t("Ручная пауза"):j.paused(System.currentTimeMillis())?Lang.t("Пауза по графику"):Lang.t("Работа идёт");
    }
    void control(Shared.Entry entry,int action){
        try{Store.control(entry,action);}
        catch(Exception e){toast(Lang.t("Проверьте статус работы и состав участников"));}
        refresh();
    }
    void activeCard(Shared.Entry entry){
        Job j=entry.job;Person owner=entry.owner;int number=entry.number;
        boolean mine=owner.id.equals(Store.id);
        space(ongoing,9);
        LinearLayout pane=box(ongoing,false,12);
        pane.setPadding(dp(12),dp(8),dp(12),dp(4));
        boolean trip=Trip.isTrip(j.title);
        GradientDrawable edge=bg(trip?(light?0xffffeeee:0xff28090c):surface,16);
        edge.setStroke(dp(trip?2:1),trip?tripColor():border);pane.setBackground(edge);
        LinearLayout heading=box(pane,true,0);
        text(heading,WorkIcon.label(j),17,jobColor(j),true).setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        if(Roster.working(this)){
            TextView edit=text(heading,Lang.t("Редактировать"),14,green,true);
            edit.setPadding(dp(8),dp(10),0,dp(10));
            edit.setOnClickListener(v->editJob(owner,j,number));
        }
        if(!j.crew.isEmpty())text(pane,j.participants(mine?Lang.t("я"):owner.name),14,gray,false);
        LinearLayout info=box(pane,true,0);info.setGravity(Gravity.CENTER_VERTICAL);
        long now=System.currentTimeMillis();boolean paused=j.paused(now);
        text(info,status(j)+" · "+date(j.begin).substring(6),13,gray,false)
            .setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView elapsed=text(info,"",19,paused?orange:green,true);
        elapsed.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);clock(elapsed,j,"");
        if(!Roster.working(this))return;
        LinearLayout line=box(pane,true,0);
        if(now<j.begin){
            compact(line,Lang.t("Отменить запуск"),()->new AlertDialog.Builder(this)
                .setTitle(Lang.t("Отменить запуск")+(j.crew.isEmpty()?"":Lang.t(" для всех"))+"?")
                .setMessage(Lang.title(j.title)).setNegativeButton(Lang.t("Назад"),null)
                .setPositiveButton(Lang.t("Отменить запуск"),(d,w)->{
                    if(System.currentTimeMillis()<j.begin)control(entry,Shared.FINISH);
                    else refresh();
                }).show(),false);
            return;
        }
        boolean coffeeTime=Shift.coffee(j.hours().phase(now,j.zoneId()));
        boolean resume=j.manualSince!=0||(paused&&coffeeTime);
        boolean night=paused&&Shift.night(j.hours().phase(now,j.zoneId()));
        Button pause=compact(line,night?Lang.t("Работать ночью"):resume?Lang.t("Возобновить"):Lang.t("Приостановить"),()->{
            if(night)control(entry,Shared.NIGHT);
            else if(resume&&Shift.coffee(j.hours().phase(System.currentTimeMillis(),j.zoneId())))
                coffee(j.hours().coffeeEnd(System.currentTimeMillis(),j.zoneId()),()->control(entry,Shared.COFFEE),()->{
                    if(j.manualSince!=0)control(entry,Shared.PLAN);
                    else toast(Lang.t("Работа возобновится после кофе-тайма"));
                });
            else control(entry,resume?Shared.RESUME:Shared.PAUSE);
        },false);
        if(mine&&j.begin==Store.pref.getLong("idleJob",0)&&j.crew.isEmpty()){
            pause.setVisibility(View.GONE);
            text(pane,Lang.t("Закроется при начале другой работы или перерыва"),12,gray,false);
        }
        pause.setContentDescription(pause.getText()+" · "+Lang.title(j.title));
        line.addView(new View(this),dp(8),1);
        Button finish=compact(line,Lang.t("Завершить"),()->{
            if(j.crew.isEmpty())control(entry,Shared.FINISH);
            else new AlertDialog.Builder(this).setTitle(Lang.t("Завершить для всех?"))
                .setMessage(Lang.title(j.title)).setNegativeButton(Lang.t("Отмена"),null)
                .setPositiveButton(Lang.t("Завершить"),(d,w)->control(entry,Shared.FINISH)).show();
        },true);
        finish.setContentDescription(Lang.t("Завершить работу ")+Lang.title(j.title));
    }
    public void onRequestPermissionsResult(int r,String[] p,int[] results){
        super.onRequestPermissionsResult(r,p,results);
        if(r==42){if(Reminders.allowed(this)&&!Reminders.precise(this))settings();else updateAlerts();return;}
        if(r==41)Exchange.schedule(this);
    }
    String date(long t){return new SimpleDateFormat("dd.MM HH:mm",Locale.ROOT).format(new Date(t));}
    String duration(Job j){
        return j.elapsed(System.currentTimeMillis());
    }
    final ArrayList<Runnable> clocks=new ArrayList<>();
    void clock(TextView view,Job job,String prefix){
        Runnable r=()->view.setText(prefix+duration(job));r.run();
        if(job.end==0)clocks.add(r);
    }
    TextView row(String a,String b,String c,boolean header){
        LinearLayout r=box(log,true,8);r.setBackground(bg(header?soft:surface,7));
        TextView first=null;int i=0;
        for(String s:new String[]{a,b,c}){
            TextView t=text(r,s,13,header?green:ink,header);
            if(i==0)first=t;
            t.setLayoutParams(new LinearLayout.LayoutParams(0,-2,i++==0?1.4f:1f));
        }
        space(log,3);return first;
    }
    void refresh(){
        synchronized(Store.class){
            clocks.clear();Person me=Shared.involved(Store.book,Store.id);int count=me.running();
            name.setText(WorkIcon.badge(me,System.currentTimeMillis())+"  "+me.name);
            int active=0,planned=0;
            long now=System.currentTimeMillis();
            for(Job j:me.jobs)if(j.begin>now)planned++;else if(j.end==0&&!j.paused(now))active++;
            count-=planned;
            state.setText(count==0?Lang.t("Свободен"):active==0?Lang.t("На паузе · ")+count:Lang.t("В работе · ")+active+(active<count?Lang.t("   Пауза · ")+(count-active):""));
            if(planned>0)state.setText((count==0?"":state.getText()+"  ·  ")+Lang.t("Запланировано · ")+planned);
            boolean working=Roster.working(this);
            if(!working)state.setText(Lang.t("Межвахта"));
            shift.setText((working?(active>0&&Shift.night(Shift.now())?Lang.t("Ночная работа"):Hours.local.status())+"  ·  ":"")+Roster.info(this)+"  ›");
            action.setVisibility(View.VISIBLE);
            microphone.setVisibility(action.getVisibility());
            state.setTextColor(count==0?green:orange);
            ongoing.removeAllViews();
            for(Shared.Entry entry:Shared.ordered(Store.book,Store.id,now,false))activeCard(entry);
            team.removeAllViews();
            for(Person p:Store.book.values()){
                boolean own=p.id.equals(Store.id);
                space(team,7);LinearLayout card=box(team,false,12);
                GradientDrawable edge=bg(surface,14);edge.setStroke(dp(1),p.id.equals(selected)?green:border);card.setBackground(edge);
                List<Shared.Entry> rows=Shared.ordered(Store.book,p.id,now,false);
                text(card,WorkIcon.badge(Shared.involved(Store.book,p.id),now)+"  "+(own?Lang.t("Я · "):"")+p.name,17,ink,true);
                if(rows.isEmpty())text(card,Lang.t("Свободен"),15,green,true);
                for(Shared.Entry entry:rows){
                    Job a=entry.job;
                    text(card,Lang.title(a.title),16,jobColor(a),Trip.isTrip(a.title));
                    if(!a.crew.isEmpty())text(card,a.participants(entry.owner.name),13,gray,false);
                    clock(text(card,"",16,orange,true),a,status(a)+" · ");
                    text(card,Lang.t("С ")+date(a.begin),13,gray,false);
                    if(!own&&working&&Shared.canEdit(entry.owner.id,a,Store.id)){
                        TextView edit=text(card,Lang.t("Редактировать общую работу"),15,green,true);
                        edit.setMinHeight(dp(48));edit.setGravity(Gravity.CENTER_VERTICAL);
                        edit.setOnClickListener(v->editJob(entry.owner,a,entry.number));
                    }
                }
                if(!own)text(card,Lang.t("Данные на ")+date(p.at)+(System.currentTimeMillis()-p.at>180000?Lang.t(" · могли устареть"):""),13,gray,false);
                card.setOnClickListener(v->{selected=p.id;limit=30;refresh();head.requestRectangleOnScreen(new android.graphics.Rect(0,0,head.getWidth(),dp(190)));});
            }
            Person p=Store.book.get(selected);head.setText(Lang.t("Журнал · ")+p.name+(p.staff.isEmpty()?"":" · № "+p.staff));
            log.removeAllViews();space(log,8);
            Button open=button(log,Lang.t("Диаграмма по дням"),this::openChart);
            open.setTextColor(green);open.setBackground(bg(soft,12));space(log,8);
            List<Shared.Entry> history=Shared.ordered(Store.book,p.id,now,true);
            boolean editable=p.id.equals(Store.id)&&working;
            if(editable&&!history.isEmpty())text(log,Lang.t("Нажмите на запись, чтобы изменить работу"),13,gray,false);
            if(history.isEmpty())text(log,Lang.t("Записей пока нет"),15,gray,false);
            else row(Lang.t("Работа"),Lang.t("Начало"),Lang.t("Конец"),true);
            for(int i=0;i<Math.min(limit,history.size());i++){
                Shared.Entry entry=history.get(i);Job a=entry.job;TextView cell=row("",date(a.begin).replace(" ","\n"),a.end==0?status(a):date(a.end).replace(" ","\n"),false);
                cell.setTextColor(jobColor(a));
                clock(cell,a,WorkIcon.label(a)+"\n");
                if(!a.crew.isEmpty())text(log,a.participants(entry.owner.name),13,gray,false);
                if(working&&Shared.canEdit(entry.owner.id,a,Store.id)){
                    int number=entry.number;
                    if(!editable){
                        TextView edit=text(log,Lang.t("Редактировать общую работу"),14,green,true);
                        edit.setMinHeight(dp(44));edit.setGravity(Gravity.CENTER_VERTICAL);
                        edit.setOnClickListener(v->editJob(entry.owner,a,number));
                    }
                    ((View)cell.getParent()).setOnClickListener(v->editJob(entry.owner,a,number));
                }
            }
            if(limit<history.size())button(log,Lang.t("Ещё записи"),()->{limit+=30;refresh();});
            version=Store.change;
        }
    }

    final Runnable tick=new Runnable(){public void run(){
        long now=System.currentTimeMillis(),minute=now/60000;
        String countdown=Roster.working(Main.this)?Shift.countdown(now,java.time.ZoneId.systemDefault()):"";
        coffeeBar.setVisibility(countdown.isEmpty()?View.GONE:View.VISIBLE);
        if(!countdown.isEmpty())coffeeBar.setText(countdown);
        if(version!=Store.change||lastMinute!=minute){lastMinute=minute;refresh();}else for(Runnable clock:clocks)clock.run();
        showIdle();
        if(chart!=null)chart.refresh();
        boolean due=Exchange.due(Main.this);
        String message=!Exchange.allowed(Main.this)?Lang.t("Разрешить Bluetooth  ›"):!due?"Bluetooth · "+Hours.fmt(Hours.local.start):Store.status;
        radio.setText(!Roster.working(Main.this)?Lang.t("Фоновая работа выключена · ")+Roster.info(Main.this):message+(!Reminders.precise(Main.this)?Lang.t("\nРазрешить будильники  ›"):Store.last>0?Lang.t("\nОбмен ")+date(Store.last):""));
        h.postDelayed(this,Roster.working(Main.this)?1000-System.currentTimeMillis()%1000:60000-System.currentTimeMillis()%60000);
    }};
    protected void onResume(){
        super.onResume();
        if(!ready||locked)return;
        if(away&&!Session.valid(this)){lock();return;}
        away=false;Session.clear(this);lastMinute=-1;Updates.clean(this);updateAlerts();Exchange.schedule(this);tick.run();
    }
    protected void onPause(){if(ready&&!locked){away=true;Session.leave(this);}h.removeCallbacks(tick);super.onPause();}
}
