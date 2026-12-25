package ru.brigada.work;

import android.content.SharedPreferences;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.security.KeyStore;
import java.security.MessageDigest;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import static ru.brigada.work.Identity.*;
import static ru.brigada.work.Wire.*;

final class QuickLogin {
    static final String BOX="quickLogin25",ASKED="quickAsked25",ALIAS="trigada_login_v1";
    static final int STRONG=BiometricManager.Authenticators.BIOMETRIC_STRONG;
    static boolean available(Screen a){
        try{return a.getSystemService(BiometricManager.class).canAuthenticate(STRONG)==BiometricManager.BIOMETRIC_SUCCESS;}
        catch(Exception e){return false;}
    }
    static KeyStore store()throws Exception{
        KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);return s;
    }
    static void disable(SharedPreferences p){
        p.edit().remove(BOX).putBoolean(ASKED,true).apply();
        try{store().deleteEntry(ALIAS);}catch(Exception ignored){}
    }
    static SecretKey create()throws Exception{
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true).setUserAuthenticationParameters(0,KeyProperties.AUTH_BIOMETRIC_STRONG)
            .setInvalidatedByBiometricEnrollment(true).build());
        return g.generateKey();
    }
    static byte[] binding(SharedPreferences p){
        return loginBinding(p.getString("req",""),p.getString("personal",""));
    }
    static void prompt(Gate a,boolean setup){
        if(a.scan!=null||!a.active||a.isFinishing())return;
        SharedPreferences p=a.prefs;
        if(!available(a)){
            a.toast(Lang.t("Биометрия недоступна. Используйте личный пароль"));
            if(setup)a.next();return;
        }
        CancellationSignal signal=new CancellationSignal();a.scan=signal;
        byte[] expected=binding(p);
        try{
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            byte[] payload;
            if(setup){
                cipher.init(Cipher.ENCRYPT_MODE,create());payload=expected;
            }else{
                String[] pair=p.getString(BOX,"").split("[.]",-1);check(pair.length==2);
                cipher.init(Cipher.DECRYPT_MODE,store().getKey(ALIAS,null),new GCMParameterSpec(128,dec(pair[0])));
                payload=dec(pair[1]);
            }
            BiometricPrompt prompt=new BiometricPrompt.Builder(a)
                .setTitle(setup?Lang.t("Включить быстрый вход"):Lang.t("Вход в Тригаду"))
                .setSubtitle(Lang.t("Подтвердите вход с помощью биометрии телефона"))
                .setAllowedAuthenticators(STRONG)
                .setNegativeButton(setup?Lang.t("Не сейчас"):Lang.t("Ввести пароль"),a.getMainExecutor(),(d,w)->a.finishScan(signal,setup))
                .build();
            prompt.authenticate(new BiometricPrompt.CryptoObject(cipher),signal,a.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                public void onAuthenticationError(int code,CharSequence message){
                    if(a.scan!=signal)return;
                    if(code!=BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED&&code!=BiometricPrompt.BIOMETRIC_ERROR_CANCELED)
                        a.toast(message.toString());
                    a.finishScan(signal,setup);
                }
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                    if(a.scan!=signal||!a.active||a.isFinishing())return;
                    try{
                        check(result.getCryptoObject()!=null&&MessageDigest.isEqual(expected,binding(p)));
                        Cipher verified=result.getCryptoObject().getCipher();
                        byte[] data=verified.doFinal(payload);
                        if(setup){
                            check(p.edit().putString(BOX,enc(verified.getIV())+"."+enc(data)).putBoolean(ASKED,true).commit());
                            a.toast(Lang.t("Вход по биометрии включён"));
                        }else check(p.contains(BOX)&&MessageDigest.isEqual(data,expected));
                        a.finishScan(signal,true);
                    }catch(Exception ex){a.scanFailure(signal,setup);}
                }
            });
        }catch(Exception ex){a.scanFailure(signal,setup);}
    }
}
