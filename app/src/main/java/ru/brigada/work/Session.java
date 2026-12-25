package ru.brigada.work;
import android.content.*;
import android.os.SystemClock;
import android.provider.Settings;
final class Session {
    static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);}
    static void leave(Context c){
        Accounts.prefs(c).edit().putLong("away",SystemClock.elapsedRealtime()).putInt("boot",boot(c)).apply();
    }
    static void clear(Context c){Accounts.prefs(c).edit().remove("away").apply();}
    static boolean valid(Context c){
        SharedPreferences p=Accounts.prefs(c);
        return p.contains("token")&&Shift.validSession(p.getLong("away",-1),SystemClock.elapsedRealtime(),p.getInt("boot",-1),boot(c));
    }
}
