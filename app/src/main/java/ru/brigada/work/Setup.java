package ru.brigada.work;
import android.app.ActivityManager;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class Setup extends Screen {
    static final String[] labels={"Устройства поблизости","Уведомления","Будильники и напоминания","Фоновая работа"};
    static final String[] reasons={
        "Для обнаружения коллег и обмена журналами по Bluetooth во время рабочей вахты.",
        "Для звонков, вибрации перед перерывами и статуса смены.",
        "Для запуска в 07:50 первого рабочего дня и сигналов по расписанию. Включите доступ для «Тригады» и вернитесь.",
        "Для обмена без интернета при выключенном экране. Разрешите работу без оптимизации батареи. На межвахте служба отключается."};
    static boolean granted(Context c,int step){
        switch(step){
            case 0:return Exchange.allowed(c);
            case 1:return Reminders.allowed(c);
            case 2:return Reminders.precise(c);
            case 3:return c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName())
                &&!c.getSystemService(ActivityManager.class).isBackgroundRestricted();
        }
        return false;
    }
    static String summary(Context c){
        int n=0;for(int i=0;i<4;i++)if(granted(c,i))n++;
        return n==4?Lang.t("Всё разрешено"):Lang.t("Разрешено ")+n+Lang.t(" из 4");
    }
    int step,attempted;
    boolean waiting,first;
    LinearLayout panel;
    Uri pkg;
    public void onCreate(Bundle b){
        super.onCreate(b);
        first=getIntent().getBooleanExtra("first",false);
        pkg=Uri.parse("package:"+getPackageName());
        if(b!=null){step=b.getInt("step");attempted=b.getInt("mask");waiting=b.getBoolean("waiting");}
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(canvas);
        scroll.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);return w;
        });
        panel=box(null,false,22);scroll.addView(panel);setContentView(scroll);
        getWindow().getInsetsController().setSystemBarsAppearance(light?24:0,24);
    }
    protected void onSaveInstanceState(Bundle b){
        b.putInt("step",step);b.putInt("mask",attempted);b.putBoolean("waiting",waiting);super.onSaveInstanceState(b);
    }
    protected void onResume(){super.onResume();if(!waiting)draw();}
    void draw(){
        if(isFinishing()||waiting)return;
        while(step<4&&granted(this,step))step++;
        panel.removeAllViews();space(panel,16);button(panel,Language.caption(),()->Language.pick(this));space(panel,10);
        text(panel,Lang.t("ТРИГАДА   /   РАЗРЕШЕНИЯ"),14,green,true);space(panel,16);
        if(step>=4){
            if(first&&attempted==0){done();return;}
            text(panel,summary(this),24,ink,true);space(panel,14);
            for(int i=0;i<4;i++){
                boolean ok=granted(this,i);final int pick=i;
                TextView row=text(panel,(ok?"✓  ":"›  ")+Lang.t(labels[i]),16,ok?green:orange,true);
                row.setPadding(0,dp(12),0,dp(12));
                if(!ok)row.setOnClickListener(v->{step=pick;draw();});
            }
            text(panel,Lang.t("Пропущенные разрешения можно выдать позже в настройках. Если прошивка отдельно ограничивает автозапуск, разрешите его в настройках телефона."),14,gray,false);
            space(panel,18);button(panel,first?Lang.t("Продолжить"):Lang.t("Готово"),this::done);
            return;
        }
        text(panel,Lang.t(labels[step]),25,ink,true);space(panel,10);
        text(panel,Lang.t(reasons[step]).replace("07:50",Hours.fmt(Math.max(0,Hours.local.start-10))),16,gray,false);space(panel,20);
        final int current=step;
        button(panel,Lang.t("Разрешить"),this::ask);
        space(panel,10);
        Button skip=button(panel,Lang.t("Пропустить"),()->{step++;draw();});
        skip.setBackground(bg(soft,12));skip.setTextColor(green);
        if(first&&step<2&&(attempted&(1<<step))==0)
            panel.post(()->{if(current==step&&hasWindowFocus()&&!waiting&&!isFinishing())ask();});
    }
    public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus&&first&&!waiting&&step<2&&!isFinishing()&&(attempted&(1<<step))==0&&!granted(this,step))ask();
    }
    void ask(){
        if(waiting||step>=4)return;
        if(granted(this,step)){step++;draw();return;}
        boolean again=(attempted&(1<<step))!=0;
        waiting=true;attempted|=1<<step;
        try{
            if(step==0&&!again){requestPermissions(Exchange.permissions,90);return;}
            if(step==1&&!again&&Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},90);return;
            }
            Intent i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,pkg);
            if(step==1)i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());
            if(step==2)i=new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,pkg);
            if(step==3&&!again&&!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()))
                i=new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,pkg);
            startActivityForResult(i,91);
        }catch(Exception e){
            try{startActivityForResult(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,pkg),91);}
            catch(Exception ignored){waiting=false;toast(Lang.t("Откройте настройки приложения вручную"));draw();}
        }
    }
    void returned(){
        if(!waiting)return;
        waiting=false;step++;panel.post(this::draw);
    }
    public void onRequestPermissionsResult(int r,String[] p,int[] res){
        super.onRequestPermissionsResult(r,p,res);if(r==90)returned();
    }
    protected void onActivityResult(int r,int result,Intent data){
        super.onActivityResult(r,result,data);if(r==91)returned();
    }
    void done(){
        Accounts.prefs(this).edit().putBoolean("setup7",true).apply();
        if(first)startActivity(new Intent(this,Gate.class));
        finish();
    }
}
