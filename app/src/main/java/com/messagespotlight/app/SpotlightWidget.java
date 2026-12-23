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
        SharedPreferences prefs = Spotlight.prefs(c);
        boolean enabled = prefs.getBoolean("widget_enabled",false);
        boolean twoColumns = prefs.getBoolean("widget_two_columns",true);
        boolean compact = twoColumns || prefs.getBoolean("widget_compact",true);
        boolean showHeader = prefs.getBoolean("widget_header",true);
        boolean translucent = prefs.getBoolean("widget_translucent",true);
        if (demo) {
            rows = Arrays.asList(
                new Row("Text message","Sample from Alex",System.currentTimeMillis(),settings),
                new Row("Discord DM","Sample from Jamie",System.currentTimeMillis()-60000,settings),
                new Row("Text message","Sample from Morgan",System.currentTimeMillis()-120000,settings),
                new Row("Discord DM","Sample from Riley",System.currentTimeMillis()-180000,settings));
        } else if (!enabled || !SpotlightListener.connected) rows = Collections.emptyList();
        int height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        // Some hosts don't report dimensions; use two rows in small sizes and four when expanded.
        int headerSpace = showHeader ? 24 : 8;
        int rowsThatFit = height > 0 ? Math.max(1,(height-headerSpace)/(compact?32:53)) : 4;
        int max = Math.min(4,rowsThatFit*(twoColumns?2:1));
        int count = Math.min(max, rows.size());
        if (!demo && enabled && SpotlightListener.connected && rows.isEmpty()) translucent = true;
        int layout = twoColumns ? (translucent ? R.layout.spotlight_widget_grid_translucent : R.layout.spotlight_widget_grid)
                : compact ? (translucent ? R.layout.spotlight_widget_compact_translucent : R.layout.spotlight_widget_compact)
                : (translucent ? R.layout.spotlight_widget_translucent : R.layout.spotlight_widget);
        RemoteViews v = new RemoteViews(c.getPackageName(),layout);
        v.setTextViewText(R.id.widget_header,(demo?"Sample alerts":"Messages") + (rows.isEmpty()?"":" · "+ count +"/"+rows.size()));
        boolean emptyLive = !demo && enabled && SpotlightListener.connected && rows.isEmpty();
        v.setViewVisibility(R.id.widget_header,(!emptyLive && (showHeader || rows.size()>count))?View.VISIBLE:View.GONE);
        if (twoColumns) {
            v.setViewVisibility(R.id.grid_line1,count>0?View.VISIBLE:View.GONE);
            v.setViewVisibility(R.id.grid_line2,count>2?View.VISIBLE:View.GONE);
        }
        v.setOnClickPendingIntent(R.id.widget_header,settings);
        v.setViewVisibility(R.id.widget_empty,count==0 && !emptyLive ? View.VISIBLE:View.GONE);
        String empty = !enabled ? "Tap to enable live messages" : !SpotlightListener.connected ? "Tap to check notification access" : "No new personal message alerts";
        v.setTextViewText(R.id.widget_empty,empty);
        v.setOnClickPendingIntent(R.id.widget_empty,settings);
        for(int i=0;i<4;i++) {
            int visibility = i<count ? View.VISIBLE : (twoColumns && i%2==1 && i==count ? View.INVISIBLE : View.GONE);
            v.setViewVisibility(ROW[i],visibility);
            if(i>=count) {
                v.setTextViewText(TITLE[i],""); v.setTextViewText(DETAIL[i],""); v.setOnClickPendingIntent(ROW[i],settings);
                continue;
            }
            Row row = rows.get(i);
            String time = DateFormat.getTimeFormat(c).format(new Date(row.time));
            if (compact) {
                String source = row.title.equals("Text message") ? "Text" : (twoColumns ? "DM" : "Discord");
                String description = row.detail.equals("New message notification") ? time : row.detail.replaceFirst("^Sample from ","");
                v.setTextViewText(TITLE[i],source + " · " + description);
                v.setTextViewText(DETAIL[i],"");
                v.setViewVisibility(DETAIL[i],View.GONE);
            } else {
                v.setTextViewText(TITLE[i],row.title + " · " + time);
                v.setTextViewText(DETAIL[i],row.detail);
                v.setViewVisibility(DETAIL[i],View.VISIBLE);
            }
            v.setContentDescription(ROW[i],row.title + " · " + time + " · " + row.detail);
            v.setOnClickPendingIntent(ROW[i],row.action==null?settings:row.action);
        }
        manager.updateAppWidget(id,v);
    }
}
