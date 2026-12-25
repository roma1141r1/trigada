package ru.brigada.work;
import android.appwidget.*;
import android.content.*;
import android.view.View;
import android.widget.RemoteViews;

public final class CountWidget extends AppWidgetProvider {
    static int active(){
        synchronized(Store.class){
            if(!Store.enrolled())return 0;
            Wire.Person p=Shared.involved(Store.book,Store.id);
            return p==null?0:p.activeCount(System.currentTimeMillis());
        }
    }
    static void update(Context c,int count){
        try{
            AppWidgetManager manager=AppWidgetManager.getInstance(c);
            ComponentName widget=new ComponentName(c,CountWidget.class);
            if(manager==null||manager.getAppWidgetIds(widget).length==0)return;
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.count_widget);
            v.setOnClickPendingIntent(R.id.open_app,Reminders.show(c));
            v.setViewVisibility(R.id.count,count==0?View.GONE:View.VISIBLE);
            v.setTextViewText(R.id.count,Integer.toString(count));
            v.setContentDescription(R.id.open_app,Lang.t("Тригада. Активных работ ")+count);
            manager.updateAppWidget(widget,v);
        }catch(RuntimeException ignored){}
    }
    public void onUpdate(Context c,AppWidgetManager m,int[] ids){
        update(c,Roster.working(c)?active():0);
    }
}
