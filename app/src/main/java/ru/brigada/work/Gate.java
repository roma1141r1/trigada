package ru.brigada.work;
import android.app.AlertDialog;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.*;

public class Gate extends Screen {
    static boolean enter;
    SharedPreferences prefs;
    LinearLayout panel;
    boolean active;
    int generation;
    CancellationSignal scan;
    AlertDialog offer;
    boolean autoPrompt=true;
    void finishScan(CancellationSignal signal,boolean open){
        if(scan!=signal)return;
        scan=null;
        if(active&&!isFinishing()&&open)next();
    }
    void scanFailure(CancellationSignal signal,boolean setup){
        if(scan!=signal)return;
        QuickLogin.disable(prefs);
        prefs.edit().remove(QuickLogin.ASKED).apply();
        toast("Биометрия недоступна. Войдите по паролю и подключите её заново");
        finishScan(signal,setup);
        if(!setup&&active)home();
    }
    void credentials(EditText user,EditText pass,boolean registration){
        user.setId(registration?R.id.new_username:R.id.username);
        user.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        user.setAutofillHints(registration?"newUsername":View.AUTOFILL_HINT_USERNAME);
        user.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
        user.setSaveEnabled(false);
        pass.setId(registration?R.id.new_password:R.id.password);
        pass.setAutofillHints(registration?"newPassword":View.AUTOFILL_HINT_PASSWORD);
        pass.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
        if(!registration){
            try{
                String fixed=new Member(prefs.getString("req","")).login;
                user.setText(fixed);
                user.setFilters(new android.text.InputFilter[]{(s,start,end,d,l,r)->d.subSequence(l,r)});
                user.setFocusable(false);user.setCursorVisible(false);user.setClickable(false);
            }catch(Exception ignored){}
        }
    }
    void verified(){
        android.view.autofill.AutofillManager manager=getSystemService(android.view.autofill.AutofillManager.class);
        if(manager!=null&&manager.isEnabled())manager.commit();
        if(!prefs.contains("token")||prefs.contains(QuickLogin.BOX)||prefs.getBoolean(QuickLogin.ASKED,false)||!QuickLogin.available(this)){
            next();return;
        }
        offer=new AlertDialog.Builder(this).setTitle("Вход по отпечатку пальца?")
            .setMessage("При следующем входе Android предложит отпечаток или другую надёжную биометрию телефона. Подойдёт любой зарегистрированный на телефоне отпечаток. Вход по паролю останется доступен.")
            .setCancelable(false)
            .setNegativeButton("Не сейчас",(d,w)->{prefs.edit().putBoolean(QuickLogin.ASKED,true).apply();next();})
            .setPositiveButton("Включить",(d,w)->QuickLogin.prompt(this,true)).show();
    }
    public void onCreate(Bundle b){
        super.onCreate(b);prefs=Accounts.prefs(this);
        if(!prefs.getBoolean("setup7",false)){startActivity(new Intent(this,Setup.class).putExtra("first",true));finish();return;}
        ScrollView sc=new ScrollView(this);sc.setBackgroundColor(canvas);
        sc.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);return w;
        });
        panel=box(null,false,24);sc.addView(panel);setContentView(sc);
        getWindow().getInsetsController().setSystemBarsAppearance(light?24:0,24);if(Session.valid(this))panel.post(this::next);else home();
    }
    protected void onStart(){super.onStart();active=true;}
    protected void onStop(){
        active=false;generation++;
        if(offer!=null){offer.dismiss();offer=null;}
        CancellationSignal old=scan;scan=null;if(old!=null)old.cancel();
        super.onStop();
    }
    protected void onRestart(){super.onRestart();if(prefs.contains("req"))home();}
    void title(String s){
        panel.removeAllViews();space(panel,30);
        text(panel,"ТРИГАДА   /   0.30",14,green,true);space(panel,12);
        text(panel,s,27,ink,true);space(panel,16);
    }
    interface Work {void run()throws Exception;}
    void async(Button btn,Work work,Runnable done,String error){
        int now=generation;btn.setEnabled(false);String label=btn.getText().toString();btn.setText("Проверка…");
        new Thread(()->{
            boolean success=false;
            try{work.run();success=true;}catch(Exception ignored){}
            boolean ok=success;
            runOnUiThread(()->{
                btn.setEnabled(true);btn.setText(label);
                if(!active||now!=generation||isFinishing())return;
                if(ok)done.run();else toast(error);
            });
        }).start();
    }
    void home(){
        if(!prefs.contains("req")){
            title("Начало работы");
            text(panel,"Для перехода с 0.25 администратор переносит журнал, сотрудники выбирают «Найти бригаду».",16,gray,false);
            space(panel,16);button(panel,"Найти бригаду",()->Transfer.launch(this,"join"));
            space(panel,12);button(panel,"Перенести из 0.25 · root",()->Transfer.launch(this,"import"));
            space(panel,18);text(panel,"Новая бригада или обычная заявка",14,gray,false);
            space(panel,22);
            button(panel,"Создать бригаду",()->register(true));space(panel,12);
            button(panel,"Вступить в бригаду",()->register(false));return;
        }
        title("Вход");
        text(panel,"Логин",14,gray,false);
        EditText user=input(panel,"Логин",32);
        EditText pass=password(panel,"Личный пароль");
        credentials(user,pass,false);
        showPasswords(panel,pass);
        space(panel,18);
        Button b=button(panel,"Войти",()->{});
        if(prefs.contains(QuickLogin.BOX)&&prefs.contains("token")){
            space(panel,12);
            Button bio=button(panel,"Войти по отпечатку",()->QuickLogin.prompt(this,false));
            bio.setBackground(bg(soft,12));bio.setTextColor(green);
            if(autoPrompt){
                autoPrompt=false;
                panel.post(()->{if(QuickLogin.available(this))QuickLogin.prompt(this,false);});
            }
        }
        if(prefs.contains("admin")){
            space(panel,12);
            Button reset=button(panel,"Забыл оба пароля",adminAccess::resetBoth);
            reset.setBackground(bg(soft,12));reset.setTextColor(green);
        }
        b.setOnClickListener(v->{
            String login=val(user).toLowerCase(Locale.ROOT),pw=pass.getText().toString();
            if(scan!=null)return;
            async(b,()->{
                Member me=new Member(prefs.getString("req",""));
                check(matches(pw,prefs.getString("personal",""))&&me.login.equals(login));
            },this::verified,"Неверный логин или пароль");
        });
    }
    void register(boolean admin){
        title(admin?"Новая бригада":"Заявка на вступление");
        EditText team=input(panel,"Название бригады",40);
        EditText name=input(panel,"ФИО",40);
        EditText user=input(panel,"Логин, например roman",32);
        EditText pass=labelled(panel,"1. Личный пароль");
        credentials(user,pass,true);
        team.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        name.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        EditText confirm=labelled(panel,"2. Повтор личного пароля");
        EditText group=admin?labelled(panel,"3. Пароль бригады"):null;
        EditText repeat=admin?labelled(panel,"4. Повтор пароля бригады"):null;
        showPasswords(panel,pass,confirm,group,repeat);
        text(panel,"Логин от 2 символов, латиница, цифры, дефис и _. Пароли от 8 символов. Сохраните пароли в надёжном месте.",14,gray,false);
        if(admin)text(panel,"Пароль бригады нужен только вам для добавления сотрудников.",14,green,true);
        space(panel,16);
        Button b=button(panel,admin?"Создать":"Получить заявку",()->{});
        space(panel,12);Button back=button(panel,"Назад",this::home);
        b.setOnClickListener(v->{
            String t=val(team),n=val(name),l=val(user).toLowerCase(Locale.ROOT),pw=pass.getText().toString(),g=admin?group.getText().toString():null;
            if(t.isEmpty()||n.isEmpty()||!l.matches("[a-z0-9_-]{2,32}")){toast("Проверьте название, ФИО и логин");return;}
            if(!validatePasswords(pass,confirm,group,repeat))return;
            back.setEnabled(false);
            async(b,()->Accounts.create(this,t,l,n,pw,g),this::verified,"Ошибка регистрации. Проверьте ФИО, название и доступность Android Keystore");
            b.postDelayed(()->back.setEnabled(true),3000);
        });
    }
    void next(){
        if(prefs.contains("token")){
            title("Открываем журнал…");
            Button retry=button(panel,"Повторить",this::next);
            async(retry,()->Store.init(this),()->{
                enter=true;startActivity(new Intent(this,Main.class));finish();
            },"Не удалось открыть журнал или ключ телефона");return;
        }
        title("Ожидаем подтверждение");
        String req=prefs.getString("req","");
        text(panel,"Скопируйте заявку и отправьте администратору. Сверьте код заявки.",16,gray,false);
        text(panel,enc(hash(req)).substring(0,12),20,ink,true);space(panel,12);
        button(panel,"Скопировать заявку",()->copy(req));space(panel,22);
        EditText answer=input(panel,"Вставьте ответ администратора",2300);answer.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        space(panel,12);Button b=button(panel,"Проверить ответ",()->{});
        b.setOnClickListener(v->{
            String token=val(answer);
            String[] root={""};
            async(b,()->{
                Member m=new Member(req);
                root[0]=Identity.open(token,m,Accounts.device().getPrivate())[0];
                check(!root[0].equals(m.pub));
            },()->new AlertDialog.Builder(this).setTitle("Сверьте ID с администратором")
                .setMessage(enc(hash(root[0])).substring(0,12))
                .setPositiveButton("Совпадает",(d,i)->{
                    if(active){prefs.edit().putString("token",token).apply();verified();}
                }).setNegativeButton("Отмена",null).show(),"Ответ не подходит к этой заявке");
        });
    }
}
