package com.messagespotlight.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;

public class SpotlightWidget extends AppWidgetProvider {
    static final class Row {
        final String title, detail;
        final long time;
        final PendingIntent action;
        Row(String title, String detail, long time, PendingIntent action) {
            this.title = title; this.detail = detail; this.time = time; this.action = action;
        }
    }
    private static final int[] ROW = {R.id.row1,R.id.row2,R.id.row3,R.id.row4};
    private static final int[] TITLE = {R.id.title1,R.id.title2,R.id.title3,R.id.title4};
    private static final int[] DETAIL = {R.id.detail1,R.id.detail2,R.id.detail3,R.id.detail4};
    private static List<Row> live = Collections.emptyList();
    private static boolean demo;

    static void setLive(Context c, List<Row> rows) {
        live = new ArrayList<>(rows);
        updateAll(c);
    }
    static void showDemo(Context c, boolean show) {
        demo = show;
        updateAll(c);
    }
    static void updateAll(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, SpotlightWidget.class));
        for (int id : ids) render(c,manager,id);
    }
    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        for (int id : ids) render(c,manager,id);
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        render(c,manager,id);
    }
    private static void render(Context c, AppWidgetManager manager, int id) {
        PendingIntent settings = PendingIntent.getActivity(c, 470, new Intent(c,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        List<Row> rows = live;
        boolean enabled = Spotlight.prefs(c).getBoolean("widget_enabled",false);
        if (demo) {
            rows = Arrays.asList(
                new Row("Text message","Sample from Alex",System.currentTimeMillis(),settings),
                new Row("Discord DM","Sample from Jamie",System.currentTimeMillis()-60000,settings),
                new Row("Text message","Sample from Morgan",System.currentTimeMillis()-120000,settings),
                new Row("Discord DM","Sample from Riley",System.currentTimeMillis()-180000,settings));
        } else if (!enabled || !SpotlightListener.connected) rows = Collections.emptyList();
        int height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        // Some hosts don't report dimensions; use two rows in small sizes and four when expanded.
        int max = height > 0 ? Math.max(1,Math.min(4,(height-28)/53)) : 4;
        int count = Math.min(max, rows.size());
        RemoteViews v = new RemoteViews(c.getPackageName(),R.layout.spotlight_widget);
        v.setTextViewText(R.id.widget_header,(demo?"Sample alerts":"Messages") + (rows.isEmpty()?"":" · "+ count +" of "+rows.size()));
        v.setOnClickPendingIntent(R.id.widget_header,settings);
        v.setViewVisibility(R.id.widget_empty,count==0?View.VISIBLE:View.GONE);
        String empty = !enabled ? "Tap to enable live messages" : !SpotlightListener.connected ? "Tap to check notification access" : "No new personal message alerts";
        v.setTextViewText(R.id.widget_empty,empty);
        v.setOnClickPendingIntent(R.id.widget_empty,settings);
        for(int i=0;i<4;i++) {
            v.setViewVisibility(ROW[i], i<count?View.VISIBLE:View.GONE);
            if(i>=count) {
                v.setTextViewText(TITLE[i],""); v.setTextViewText(DETAIL[i],""); v.setOnClickPendingIntent(ROW[i],settings);
                continue;
            }
            Row row = rows.get(i);
            v.setTextViewText(TITLE[i],row.title + " · " + DateFormat.getTimeFormat(c).format(new Date(row.time)));
            v.setTextViewText(DETAIL[i],row.detail);
            v.setOnClickPendingIntent(ROW[i],row.action==null?settings:row.action);
        }
        manager.updateAppWidget(id,v);
    }
}
