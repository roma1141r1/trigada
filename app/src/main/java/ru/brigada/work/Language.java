package ru.brigada.work;

import android.app.*;
import android.content.res.Configuration;
import android.content.SharedPreferences;

public final class Language extends Application {
    private static final String[] codes={"auto","ru","en"};
    public void onCreate(){
        super.onCreate();
        Hours.local=Roster.get(this).hours;
        apply(getResources().getConfiguration());
    }
    public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        apply(c);
    }
    private SharedPreferences prefs(){return getSharedPreferences("interface",MODE_PRIVATE);}
    private String mode(){return prefs().getString("language","auto");}
    private void apply(Configuration c){
        String code=mode();
        if("auto".equals(code))code=c.getLocales().get(0).getLanguage();
        Lang.english=!"ru".equals(code);
    }
    static String caption(){return Lang.english?"Language · English":"Язык · Русский";}
    static void pick(Activity a){
        Language app=(Language)a.getApplication();
        int index=java.util.Arrays.asList(codes).indexOf(app.mode());
        new AlertDialog.Builder(a).setTitle("Язык / Language")
            .setSingleChoiceItems(new String[]{Lang.english?"System default":"Как на телефоне","Русский","English"},index,(d,i)->{
                d.dismiss();
                if(index==i)return;
                app.prefs().edit().putString("language",codes[i]).apply();
                app.apply(a.getResources().getConfiguration());
                a.recreate();
            }).show();
    }
}
