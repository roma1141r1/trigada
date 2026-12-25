package ru.brigada.work;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;

public class Install extends Screen {
    public void onCreate(Bundle b){
        super.onCreate(b);
        try{
            PackageInfo next=Updates.verify(this,Updates.ready(this));
            new AlertDialog.Builder(this).setTitle(Lang.t("Тригада ")+next.versionName)
                .setMessage(Lang.t("Получено от администратора по Bluetooth. Подпись совпадает. Android запросит подтверждение обновления."))
                .setPositiveButton(Lang.t("Установить"),(d,i)->install())
                .setNegativeButton(Lang.t("Позже"),(d,i)->finish()).setOnCancelListener(d->finish()).show();
        }catch(Exception e){toast(Lang.t("Нет подходящего обновления"));finish();}
    }
    void install(){
        try{
            if(!getPackageManager().canRequestPackageInstalls()){
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())),15);return;
            }
            Updates.verify(this,Updates.ready(this));
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(ApkProvider.READY,ApkProvider.MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception e){toast(Lang.t("Не удалось открыть установщик Android"));}
        finish();
    }
    protected void onActivityResult(int req,int code,Intent data){
        super.onActivityResult(req,code,data);
        if(req==15&&getPackageManager().canRequestPackageInstalls())install();
        else{toast(Lang.t("Установка отложена"));finish();}
    }
}
