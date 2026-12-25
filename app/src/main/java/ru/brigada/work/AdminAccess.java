package ru.brigada.work;

import android.app.*;
import android.content.*;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.biometrics.BiometricManager;
import android.os.*;
import android.security.keystore.*;
import android.view.*;
import android.widget.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.check;

final class AdminAccess {
    static final String ALIAS="brigada.team.v1", BOX="teamBox";
    static SecretKey keyForTeam(boolean create)throws Exception{
        KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);
        if(s.containsAlias(ALIAS))return (SecretKey)s.getKey(ALIAS,null);
        check(create);
        KeyGenerator generator=KeyGenerator.getInstance("AES","AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
        return generator.generateKey();
    }
    static String seal(String pass,String req)throws Exception{
        return protectTeam(keyForTeam(true),pass,req);
    }
    static Member owner(SharedPreferences p)throws Exception{
        check(p.contains("admin"));
        Member m=new Member(p.getString("req",""));
        requireOwner(m,Accounts.device(),p.getString("token",""));
        return m;
    }
    static String read(SharedPreferences p)throws Exception{
        Member m=owner(p);
        return revealTeam(keyForTeam(false),p.getString(BOX,""),m.req);
    }
    static class SamePassword extends Exception{}
    static class WrongPassword extends Exception{}
    static synchronized void replace(SharedPreferences p,String personal,String team,boolean remember)throws Exception{
        Member me=owner(p);
        check(team.trim().length()>=8&&personal!=null);
        SharedPreferences.Editor e=p.edit();
        if(remember){
            if(!matches(team,p.getString("admin","")))throw new WrongPassword();
        }else{
            check(!team.equals(personal));
            if(!personal.isEmpty()){
                check(personal.trim().length()>=8);
                e.putString("personal",verifier(personal)).remove("away").remove(QuickLogin.BOX).remove(QuickLogin.ASKED);
            }else if(matches(team,p.getString("personal","")))throw new SamePassword();
            e.putString("admin",verifier(team));
        }
        e.putString(BOX,seal(team,me.req));
        check(e.commit());
    }
    final Screen a;
    final SharedPreferences prefs;
    AlertDialog dialog;
    CancellationSignal signal;
    Runnable after;
    boolean resumed;
    AdminAccess(Screen screen){a=screen;prefs=Accounts.prefs(a);}
    void confirm(Runnable action){
        if(!prefs.contains("admin")||signal!=null)return;
        if(!a.getSystemService(KeyguardManager.class).isDeviceSecure()){
            a.toast(Lang.t("Нужен PIN, графический ключ или пароль блокировки телефона"));return;
        }
        CancellationSignal current=new CancellationSignal();signal=current;
        try{
            new BiometricPrompt.Builder(a).setTitle(Lang.t("Тригада · Администратор"))
                .setSubtitle(Lang.t("Подтвердите блокировку экрана для доступа к паролям"))
                .setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build().authenticate(current,a.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                        if(signal!=current)return;signal=null;
                        if(result.getAuthenticationType()!=BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL)return;
                        after=action;dispatch();
                    }
                    public void onAuthenticationError(int code,CharSequence why){
                        if(signal==current){signal=null;a.toast(why.toString());}
                    }
                });
        }catch(Exception e){signal=null;a.toast(Lang.t("Не удалось вызвать проверку блокировки телефона"));}
    }
    void dispatch(){
        if(resumed&&after!=null&&!a.isFinishing()&&!a.isDestroyed()){
            Runnable action=after;after=null;action.run();
        }
    }
    void resume(){resumed=true;dispatch();}
    void hide(){resumed=false;if(dialog!=null)dialog.dismiss();dialog=null;}
    void close(){hide();after=null;if(signal!=null)signal.cancel();signal=null;}
    AlertDialog.Builder builder(String title,LinearLayout l){
        ScrollView sc=new ScrollView(a);sc.addView(l);
        return new AlertDialog.Builder(a).setTitle(title).setView(sc).setNegativeButton(Lang.t("Закрыть"),null);
    }
    void show(AlertDialog d){
        dialog=d;d.show();
    }
    void resetBoth(){
        confirm(()->form(true,false));
    }
    void reveal(){
        confirm(()->{
            try{
                Member m=owner(prefs);
                LinearLayout l=a.box(null,false,20);
                a.text(l,Lang.t("Название бригады"),14,a.gray,false);a.text(l,m.team,18,a.ink,true);
                a.text(l,Lang.t("Логин администратора"),14,a.gray,false);a.text(l,m.login,18,a.ink,true);
                a.space(l,10);
                boolean stored=prefs.contains(BOX);
                TextView value=a.text(l,"",17,a.ink,true);
                if(stored){
                    a.text(l,Lang.t("Пароль бригады скроется через 30 секунд"),13,a.gray,false);
                    try{value.setText(read(prefs));}catch(Exception e){value.setText(Lang.t("Пароль недоступен. Задайте новый."));}
                }else{
                    value.setText(Lang.t("В прежней версии пароль не сохранялся для просмотра."));
                    a.space(l,8);
                    a.button(l,Lang.t("Сохранить известный пароль"),()->{dialog.dismiss();form(false,true);});
                }
                a.space(l,10);a.button(l,Lang.t("Сменить пароль бригады"),()->{dialog.dismiss();form(false,false);});
                AlertDialog d=builder(Lang.t("Доступ бригады"),l).create();
                d.setOnDismissListener(x->value.setText(""));
                show(d);value.postDelayed(()->{if(d.isShowing())d.dismiss();},30000);
            }catch(Exception e){a.toast(Lang.t("На этом телефоне нет ключа администратора"));}
        });
    }
    void form(boolean both,boolean remember){
        Member me;
        try{me=owner(prefs);}catch(Exception e){a.toast(Lang.t("Ключ администратора недоступен"));return;}
        LinearLayout l=a.box(null,false,20);
        a.text(l,me.team+" · @"+me.login,17,a.ink,true);
        a.text(l,remember?Lang.t("Введите текущий пароль один раз для защищённого хранения."):Lang.t("От 8 символов. Личный пароль и пароль бригады должны отличаться. Журнал и сотрудники сохранятся."),14,a.gray,false);
        EditText personal=both?a.labelled(l,Lang.t("1. Новый личный пароль")):null;
        EditText again=both?a.labelled(l,Lang.t("2. Повтор личного пароля")):null;
        EditText team=a.labelled(l,remember?Lang.t("Текущий пароль бригады"):(both?"3. ":"1. ")+Lang.t("Новый пароль бригады"));
        EditText repeat=remember?null:a.labelled(l,(both?"4. ":"2. ")+Lang.t("Повтор пароля бригады"));
        a.showPasswords(l,personal,again,team,repeat);
        AlertDialog d=builder(both?Lang.t("Новые пароли"):Lang.t("Пароль бригады"),l).setPositiveButton(Lang.t("Сохранить"),null).create();
        show(d);Button ok=d.getButton(-1);
        ok.setOnClickListener(v->{
            String pw=both?personal.getText().toString():"",g=team.getText().toString();
            if(!a.validatePasswords(personal,again,team,repeat))return;
            ok.setEnabled(false);d.setCancelable(false);d.getButton(-2).setEnabled(false);
            new Thread(()->{
                String error=null;
                try{replace(prefs,pw,g,remember);}
                catch(SamePassword e){error=Lang.t("Этот пароль уже используется для входа. Выберите другой для бригады");}
                catch(WrongPassword e){error=Lang.t("Неверный текущий пароль бригады");}
                catch(Exception e){error=Lang.t("Не удалось сохранить данные на телефоне");}
                String message=error;
                a.runOnUiThread(()->{
                    if(!d.isShowing())return;
                    if(message==null){
                        d.dismiss();a.toast(Lang.t("Сохранено"));
                        if(both&&a instanceof Gate)((Gate)a).next();
                    }else{
                        d.setCancelable(true);d.getButton(-2).setEnabled(true);ok.setEnabled(true);
                        team.requestFocus();team.setError(message);
                    }
                });
            }).start();
        });
    }
}
