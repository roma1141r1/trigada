package ru.brigada.work;
import android.accounts.*;
import android.app.*;
import android.content.*;
import android.os.SystemClock;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.common.api.Scope;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Tasks;
import static com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient;
import static ru.brigada.work.Wire.*;

final class DriveSync {
    static final int PICK=4310,ALLOW=4311;
    static final String ACCOUNT="driveAccount30",PENDING="drivePending30",STATUS="driveStatus30";
    static final AtomicBoolean busy=new AtomicBoolean();
    static volatile long next;
    static void menu(Main a){
        LinearLayout l=a.box(null,false,20);
        ScrollView sc=new ScrollView(a);sc.addView(l);
        AlertDialog d=new AlertDialog.Builder(a).setTitle(Lang.t("Личный Google Диск")).setView(sc).setNegativeButton(Lang.t("Закрыть"),null).create();
        String email=Store.pref.getString(ACCOUNT,"");
        a.text(l,email.isEmpty()?Lang.t("Аккаунт не подключён"):email,17,a.ink,true);a.space(l,8);
        a.text(l,busy.get()?Lang.t("Идёт синхронизация…"):Store.pref.getString(STATUS,""),15,a.green,false);
        a.space(l,10);
        a.text(l,Lang.t("Личная копия всего журнала в скрытой папке приложения. Проверка каждые 15 минут в часы обмена. Между телефонами работает Bluetooth."),15,a.ink,false);
        a.space(l,8);
        a.text(l,(Store.pref.contains("admin")?Lang.t("Пароль бригады защищён ключом этого телефона. "):"")+Lang.t("Личный пароль остаётся на телефоне. Копия не заменяет регистрацию устройства после удаления приложения."),14,a.gray,false);
        if(Store.pref.contains("drive29"))a.text(l,Lang.t("Прежний файл 0.29 сохранён. Для автообмена выберите Google-аккаунт."),14,a.gray,false);
        a.space(l,12);
        if(!email.isEmpty()){
            a.button(l,Lang.t("Синхронизировать сейчас"),()->{d.dismiss();begin(a,email,true);});a.space(l,8);
            a.button(l,Lang.t("Отключить аккаунт"),()->{
                if(busy.get()){a.toast(Lang.t("Дождитесь завершения"));return;}
                Store.pref.edit().remove(ACCOUNT).remove(PENDING).remove(STATUS).apply();d.dismiss();
                a.toast(Lang.t("Синхронизация отключена. Копия сохранена."));
            });a.space(l,8);
        }
        a.button(l,email.isEmpty()?Lang.t("Подключить Google"):Lang.t("Сменить аккаунт"),()->{
            if(busy.get()){a.toast(Lang.t("Дождитесь завершения"));return;}
            d.dismiss();
            try{a.startActivityForResult(AccountManager.newChooseAccountIntent(null,null,new String[]{"com.google"},null,null,null,null),PICK);}
            catch(Exception e){a.toast(Lang.t("Нет системного выбора аккаунта Google"));}
        });
        d.show();
    }
    static boolean result(Main a,int code,int result,Intent data){
        if(code!=PICK&&code!=ALLOW)return false;
        if(result!=Activity.RESULT_OK||data==null||!a.ready||a.locked||!Session.valid(a)){
            Store.pref.edit().remove(PENDING).apply();return true;
        }
        if(code==PICK){
            String name=data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
            if(name!=null&&!name.isEmpty()&&"com.google".equals(data.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE)))begin(a,name,true);
            else a.toast(Lang.t("Нужен аккаунт Google"));
        }else{
            String email=Store.pref.getString(PENDING,"");Store.pref.edit().remove(PENDING).apply();
            if(email.isEmpty())return true;
            try{
                AuthorizationResult r=getAuthorizationClient(a).getAuthorizationResultFromIntent(data);
                if(busy.compareAndSet(false,true))authorized(a,email,r,true);
            }catch(Exception e){error(a,e,true);}
        }
        return true;
    }
    static void auto(Context c){
        if(SystemClock.elapsedRealtime()<next||busy.get()||Store.pref.contains(PENDING))return;
        String email=Store.pref.getString(ACCOUNT,"");
        if(!email.isEmpty())begin(c,email,false);
    }
    static void begin(Context ctx,String email,boolean manual){
        if(!busy.compareAndSet(false,true))return;
        Context app=ctx.getApplicationContext();
        if(manual)notify(app,Lang.t("Проверяем доступ к Google Диску…"));
        try{
            AuthorizationRequest req=AuthorizationRequest.builder().setAccount(new Account(email,"com.google"))
                .setRequestedScopes(Collections.singletonList(new Scope(GoogleDisk.SCOPE))).build();
            getAuthorizationClient(app).authorize(req).addOnSuccessListener(r->authorized(ctx,email,r,manual))
                .addOnFailureListener(e->error(app,e,manual)).addOnCanceledListener(()->finish(app,Lang.t("Вход отменён"),manual,false));
        }catch(Exception e){error(app,e,manual);}
    }
    static void authorized(Context ctx,String email,AuthorizationResult r,boolean manual){
        Context c=ctx.getApplicationContext();
        if(r.hasResolution()){
            if(!manual||!(ctx instanceof Main)||((Main)ctx).isFinishing()||((Main)ctx).isDestroyed()||((Main)ctx).locked){
                finish(c,Lang.t("Подтвердите доступ в профиле"),manual,false);return;
            }
            try{
                Store.pref.edit().putString(PENDING,email).apply();
                ((Main)ctx).startIntentSenderForResult(r.getPendingIntent().getIntentSender(),ALLOW,null,0,0,0);
                busy.set(false);
            }catch(Exception e){Store.pref.edit().remove(PENDING).apply();error(c,e,true);}
            return;
        }
        String token=r.getAccessToken();
        if(token==null||token.isEmpty()){finish(c,Lang.t("Google не выдал доступ"),manual,false);return;}
        new Thread(()->{
            try{
                GoogleDisk drive=new GoogleDisk(token,Store.rootText);
                byte[] origin=drive.find();
                byte[] plain=sync(origin,Store.pref.contains("admin"));
                if(plain!=null){
                    if(origin!=null)check(Arrays.equals(origin,drive.read()));
                    drive.write(CloudData.seal(plain,Store.group,Store.rootText));
                }
                Store.pref.edit().putString(ACCOUNT,email).remove("drive29").remove("driveStatus29").apply();
                finish(c,Lang.t("Синхронизировано · ")+android.text.format.DateFormat.format("dd.MM HH:mm",new Date()),manual,true);
            }catch(Exception e){error(c,e,manual);}
        },"Trigada-Drive").start();
    }
    static byte[] sync(byte[] origin,boolean admin)throws Exception{
        byte[] before=null;String box="";
        if(origin!=null){
            before=CloudData.open(origin,Store.group,Store.rootText);
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(before))){
                box=in.readUTF();
                byte[] raw=new byte[in.available()];in.readFully(raw);
                Store.cloud(unpack(raw));
            }
        }
        if(admin){
            String local=Store.pref.getString(AdminAccess.BOX,"");
            if(!local.isEmpty())box=local;
            else if(!box.isEmpty()){
                String pass=Identity.revealTeam(AdminAccess.keyForTeam(false),box,Store.me.req);
                check(Identity.matches(pass,Store.pref.getString("admin","")));
                synchronized(AdminAccess.class){
                    if(!Store.pref.contains(AdminAccess.BOX))check(Store.pref.edit().putString(AdminAccess.BOX,box).commit());
                }
            }
        }else box="";
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(buf);out.writeUTF(box);out.write(Store.cloud(null));
        byte[] now=buf.toByteArray();
        return Arrays.equals(now,before)?null:now;
    }
    static void error(Context c,Exception e,boolean manual){
        String msg=Lang.t("Ошибка синхронизации · ")+e.getClass().getSimpleName();
        if(e instanceof ApiException){
            int code=((ApiException)e).getStatusCode();
            msg=code==10?Lang.t("Google 10 · Проверьте регистрацию приложения OAuth и SHA-1"):Lang.t("Google Play · код ")+code;
        }else if(e instanceof GoogleDisk.HttpError){
            int n=((GoogleDisk.HttpError)e).status;
            msg="Google Drive · "+n+(n==403?Lang.t(" · Проверьте разрешения и Drive API"):n==401?Lang.t(" · Подключите аккаунт заново"):"");
        }else if(e instanceof java.security.GeneralSecurityException)msg=Lang.t("Копия не прошла проверку. Загрузка остановлена.");
        finish(c,msg,manual,false);
    }
    static void finish(Context c,String msg,boolean manual,boolean ok){
        Store.pref.edit().putString(STATUS,msg).apply();next=SystemClock.elapsedRealtime()+(ok?900000:180000);
        busy.set(false);if(manual)notify(c,msg);
    }
    static void notify(Context c,String msg){
        new android.os.Handler(c.getMainLooper()).post(()->Toast.makeText(c,msg,Toast.LENGTH_LONG).show());
    }
}
