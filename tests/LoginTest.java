package ru.brigada.work;
import java.util.*;
import java.security.MessageDigest;
import javax.crypto.*;
import javax.crypto.spec.*;
class LoginTest {
    public static void main(String[] args)throws Exception{
        byte[] token=Identity.loginBinding("account1","verifier1");
        assert token.length==32;
        KeyGenerator keys=KeyGenerator.getInstance("AES");keys.init(256);
        SecretKey key=keys.generateKey();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key);
        String box=Identity.enc(cipher.getIV())+"."+Identity.enc(cipher.doFinal(token));
        String[] parts=box.split("[.]",-1);
        Cipher read=Cipher.getInstance("AES/GCM/NoPadding");
        read.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Identity.dec(parts[0])));
        byte[] unlocked=read.doFinal(Identity.dec(parts[1]));
        assert MessageDigest.isEqual(unlocked,Identity.loginBinding("account1","verifier1"));
        assert !MessageDigest.isEqual(unlocked,Identity.loginBinding("account2","verifier1"));
        assert !MessageDigest.isEqual(unlocked,Identity.loginBinding("account1","verifier2"));
        System.out.println("OK: quick login data bound to profile and password verifier (JVM)");
    }
}
