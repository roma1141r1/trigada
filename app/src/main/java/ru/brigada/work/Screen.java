package ru.brigada.work;
import android.app.Activity;
import android.app.AlertDialog;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import java.util.*;
import java.text.SimpleDateFormat;
import static ru.brigada.work.Wire.*;

class Screen extends Activity {
    int ink=0xfff4f7fa,green=0xff69e6c2,gray=0xffadb6bd,orange=0xffffbc80,white=-1,black=0xff000000;
    boolean light;
    AdminAccess adminAccess;
    protected void onResume(){super.onResume();if(adminAccess!=null)adminAccess.resume();}
    protected void onPause(){if(adminAccess!=null)adminAccess.hide();super.onPause();}
    protected void onDestroy(){if(adminAccess!=null)adminAccess.close();super.onDestroy();}
    int canvas=0xff000000,surface=0xff000000,border=0xff34393d,soft=0xff142a25,warm=0xff361e13;
    protected void onCreate(Bundle b){
        light=Accounts.prefs(this).getBoolean("light",false);
        if(light){
            setTheme(R.style.Day);
            ink=0xff102429;green=0xff006a59;gray=0xff506168;orange=0xff993e0d;
            canvas=0xfff5f7f8;surface=0xffffffff;border=0xffccd7db;soft=0xffd9efe8;warm=0xffffe9d9;
        }
        super.onCreate(b);adminAccess=new AdminAccess(this);
    }
    int tripColor(){return light?0xffb31220:0xffff686e;}
    int jobColor(Wire.Job j){return Trip.isTrip(j.title)?tripColor():ink;}
    int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    GradientDrawable bg(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    LinearLayout box(LinearLayout parent,boolean row,int pad){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
        l.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));
        if(parent!=null)parent.addView(l,new LinearLayout.LayoutParams(-1,-2));return l;
    }
    void space(LinearLayout l,int v){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(v)));}
    TextView text(LinearLayout l,String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(3),0,dp(3));if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t);return t;
    }
    Button button(LinearLayout l,String s,Runnable run){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(light?white:black);b.setTextSize(16);
        b.setBackground(bg(green,13));b.setOnClickListener(v->run.run());
        l.addView(b,new LinearLayout.LayoutParams(-1,dp(50)));return b;
    }
    EditText input(LinearLayout l,String hint,int max){
        EditText e=new EditText(this);e.setHint(hint);e.setSingleLine();e.setTextColor(ink);e.setHintTextColor(gray);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        l.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    EditText password(LinearLayout l,String hint){
        EditText e=input(l,hint,128);
        e.setInputType(129);e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return e;
    }
    EditText labelled(LinearLayout l,String label){
        TextView title=text(l,label,14,green,true);
        EditText e=password(l,"");
        e.setId(View.generateViewId());e.setSaveEnabled(false);
        title.setLabelFor(e.getId());
        return e;
    }
    void showPasswords(LinearLayout l,EditText... fields){
        CheckBox show=new CheckBox(this);show.setText(Lang.t("Показать введённые пароли"));show.setTextColor(ink);
        show.setOnCheckedChangeListener((v,on)->{
            for(EditText e:fields)if(e!=null){
                int pos=e.getSelectionEnd();
                e.setTransformationMethod(on?null:android.text.method.PasswordTransformationMethod.getInstance());
                e.setSelection(Math.max(0,Math.min(e.length(),pos)));
            }
        });
        show.setChecked(true);l.addView(show);
    }
    boolean validatePasswords(EditText... fields){
        String[] values=new String[4];
        for(int i=0;i<4;i++)if(fields[i]!=null){
            fields[i].setError(null);values[i]=fields[i].getText().toString();
        }
        Passwords.Error issue=Passwords.validate(values);
        if(issue==null)return true;
        EditText field=fields[issue.field];
        field.requestFocus();field.setError(issue.message);return false;
    }
    String val(EditText t){return t.getText().toString().trim();}
    void copy(String token){
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(Lang.t("Тригада"),token));
        toast(Lang.t("Скопировано"));
    }
}
