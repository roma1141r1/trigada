package ru.brigada.work;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.*;

public final class Transfer extends Screen {
    LinearLayout panel;
    final Handler handler=new Handler(Looper.getMainLooper());
    final BlockingQueue<Boolean> decision=new ArrayBlockingQueue<>(1);
    Nearby nearby;
    volatile boolean ended;
    volatile boolean installed;
    boolean boss;
    Person selected;
    String personal;
    static void launch(Screen a,String mode){
        a.startActivity(new Intent(a,Transfer.class).putExtra("mode",mode));
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        ScrollView sc=new ScrollView(this);sc.setBackgroundColor(canvas);
        sc.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);return w;
        });
        panel=box(null,false,22);sc.addView(panel);setContentView(sc);
        String mode=getIntent().getStringExtra("mode");
        boss="host".equals(mode);
        SharedPreferences prefs=Accounts.prefs(this);
        if(boss){
            if(!Store.enrolled()||!prefs.contains("admin")||!prefs.getBoolean("moved27",false)){finish();return;}
            choose();
        }else if(prefs.contains("req")){finish();}
        else if("import".equals(mode)){
            title("Перенос из 0.25");
            note("Сначала обменяйтесь журналами со всеми сотрудниками в старом приложении. Поставьте работы на паузу и больше не меняйте старый журнал.");
            note("С разрешения root прочитаем только файл journal2. Старая версия останется без изменений. Перед сохранением вы увидите состав бригады.");
            importOptions();
        }else passwordForm(null);
    }
    void title(String s){panel.removeAllViews();text(panel,s,23,ink,true);space(panel,12);}
    void note(String s){text(panel,s,15,gray,false);space(panel,12);}
    void cancel(){space(panel,12);Button b=button(panel,"Назад",this::finish);b.setBackground(bg(soft,12));b.setTextColor(green);}
    void importOptions(){
        button(panel,"Прочитать через Magisk",()->preview(null));
        space(panel,10);
        button(panel,"Выбрать файл журнала",()->{
            try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),28);}
            catch(ActivityNotFoundException e){toast("Системный выбор файла недоступен");}
        });
        cancel();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==28&&result==RESULT_OK&&data!=null&&data.getData()!=null&&"content".equals(data.getData().getScheme()))preview(data.getData());
    }
    void preview(android.net.Uri uri){
        title("Проверка журнала…");
        new Thread(()->{
            try{
                byte[] raw;
                if(uri==null)raw=Legacy.root();
                else try(InputStream in=getContentResolver().openInputStream(uri)){
                    if(in==null)throw new IOException();
                    raw=Legacy.read(in);
                }
                Book old=Legacy.decodeJournal(raw);
                Member owner;
                try{owner=Migration.inspect(old);}
                catch(Exception invalid){throw new Legacy.Problem("J04 · Журнал прочитан ("+old.size()+" профилей), но проверка записей и подписей не пройдена. "+invalid.getClass().getSimpleName());}
                int total=0;for(Person p:old.values())total+=p.jobs.size();
                final int count=total;
                runOnUiThread(()->{
                    if(ended)return;
                    title(owner.team+" · 0.25");
                    note("Администратор · "+owner.name+"\nПрофилей "+old.size()+" · работ "+count);
                    java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("dd.MM HH:mm",Locale.ROOT);
                    for(Person p:old.values())note(p.name+" · "+p.jobs.size()+" работ\nДанные на "+fmt.format(new Date(p.at)));
                    note("Если кого-то нет или данные устарели, вернитесь и обновите старый журнал.");
                    button(panel,"Перенести в новую бригаду",()->passwordForm(old));cancel();
                });
            }catch(Exception e){
                String msg=e instanceof Legacy.Problem?e.getMessage():(uri==null?"R07 · Ошибка чтения через su. ":"J05 · Ошибка доступа к файлу. ")+e.getClass().getSimpleName();
                runOnUiThread(()->{
                    if(ended)return;
                    title("Перенос из 0.25");note(msg);note("Старый журнал не изменён.");importOptions();
                });
            }
        }).start();
    }
    void passwordForm(Book old){
        title(old==null?"Найти бригаду":"Новые пароли");
        note(old==null?"Задайте личный пароль для этого телефона. Администратор выберет ваш прежний профиль.":"Придумайте разные пароли от 8 символов. Старые пароли не копируются.");
        EditText pass=labelled(panel,"Личный пароль"),again=labelled(panel,"Повтор личного пароля");
        EditText group=old==null?null:labelled(panel,"Новый пароль бригады");
        EditText repeat=old==null?null:labelled(panel,"Повтор пароля бригады");
        showPasswords(panel,pass,again,group,repeat);space(panel,12);
        button(panel,old==null?"Найти бригаду":"Сохранить и открыть",()->{
            if(!validatePasswords(pass,again,group,repeat))return;
            String pw=pass.getText().toString(),gp=group==null?null:group.getText().toString();
            title("Подготовка…");
            new Thread(()->{
                try{
                    if(old!=null){
                        MoveStore.migrate(this,old,pw,gp);
                        installed=true;success();
                    }else{
                        personal=verifier(pw);runOnUiThread(this::startRadio);
                    }
                }catch(Exception e){fail("Не удалось сохранить профиль. Проверьте свободное место и повторите.");}
            }).start();
        });cancel();
    }
    void choose(){
        title("Подключить сотрудника");
        note("Выберите сотрудника, который сейчас рядом. На его телефоне откройте «Найти бригаду».");
        int count=0;
        for(Person p:Store.book.values())try{
            if(!MoveStore.slot(p))continue;
            Member m=new Member(p.request);count++;
            Button b=button(panel,p.name+(Store.pref.contains("user:"+m.login)?" · повтор":""),()->approve(p));b.setTextSize(14);space(panel,7);
        }catch(Exception ignored){}
        if(count==0)note("Свободных профилей нет. Нового сотрудника можно добавить через обычную заявку.");
        cancel();
    }
    void approve(Person p){
        title(p.name);note("Проверьте имя. После подтверждения этот профиль будет закреплён за выбранным телефоном.");
        EditText pw=password(panel,"Пароль бригады");
        button(panel,"Начать подключение",()->{
            String value=pw.getText().toString();pw.setText("");title("Проверка…");
            new Thread(()->{
                try{
                    check(matches(value,Store.pref.getString("admin","")));
                    selected=p;runOnUiThread(this::startRadio);
                }catch(Exception e){fail("Проверьте пароль бригады");}
            }).start();
        });cancel();
    }
    void startRadio(){
        if(ended)return;
        if(!Exchange.allowed(this)||!Exchange.bluetooth(this)){fail("Включите Bluetooth и разрешите доступ к устройствам поблизости.");return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        title(boss?"Ожидаем сотрудника":"Ищем администратора");
        note("Оставьте экраны обоих телефонов открытыми. На подключение есть 3 минуты.");cancel();
        handler.postDelayed(()->fail("Время подключения истекло. Повторите на обоих устройствах."),180000);
        try{nearby=new Nearby(this);nearby.start(boss);}catch(Exception e){fail("Не удалось запустить Bluetooth. Проверьте разрешения.");}
    }
    boolean confirmCode(String code)throws Exception{
        runOnUiThread(()->{
            if(ended)return;
            title("Сверьте код");
            if(boss)note(selected.name);
            TextView t=text(panel,code,24,green,true);t.setTypeface(android.graphics.Typeface.MONOSPACE);
            note("Сравните все символы на обоих экранах. Подтвердите только при полном совпадении.");
            button(panel,"Код совпадает",()->{
                title("Передача журнала…");note("Дождитесь подтверждения на обоих телефонах.");
                decision.offer(true);
            });cancel();
        });
        return Boolean.TRUE.equals(decision.poll(150,TimeUnit.SECONDS))&&!ended;
    }
    void exchange(InputStream input,OutputStream output)throws Exception{
        if(boss){
            Join.host(input,output,Accounts.device(),selected,this::confirmCode,new Join.Host(){
                public String authorize(Member m)throws Exception{check(!ended);return MoveStore.reserve(m);}
                public Book snapshot()throws Exception{return Store.forGroup(Store.group);}
                public void received(Book ack)throws Exception{Store.accept(Store.group,ack);}
            });
        }else{
            Join.client(input,output,Accounts.device(),this::confirmCode,(b,m,token)->{
                check(!ended);MoveStore.install(this,b,m,token,personal,null);installed=true;
            });
        }
        success();
    }
    void stop(){
        ended=true;handler.removeCallbacksAndMessages(null);decision.offer(false);
        if(nearby!=null)nearby.close();
    }
    void success(){
        runOnUiThread(()->{
            if(ended)return;stop();
            if(boss){toast("Подключён сотрудник · "+selected.name);finish();return;}
            toast("Журнал перенесён. Введите новый личный пароль");
            startActivity(new Intent(this,Gate.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();
        });
    }
    void fail(String message){
        runOnUiThread(()->{
            if(ended)return;
            if(installed){success();return;}
            stop();title("Подключение остановлено");note(message);cancel();
        });
    }
    protected void onStop(){super.onStop();if(nearby!=null&&!ended){stop();finish();}}
    protected void onDestroy(){stop();super.onDestroy();}
}
