package com.messagespotlight.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.os.Bundle;
import android.net.Uri;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;
import java.util.*;

public class SpotlightWidget extends AppWidgetProvider {
    static final class Row {
        final String title, detail, pkg, key;
        final boolean other, clearable;
        final long time;
        final PendingIntent action;
        Row(String title, String detail, long time, PendingIntent action) {
            this(title,detail,time,action,"",false,"sample:"+detail,true);
        }
        Row(String title,String detail,long time,PendingIntent action,String pkg,boolean other,String key) {
            this(title,detail,time,action,pkg,other,key,true);
        }
        Row(String title,String detail,long time,PendingIntent action,String pkg,boolean other,String key,boolean clearable) {
            this.title=title; this.detail=detail; this.time=time; this.action=action; this.pkg=pkg; this.other=other; this.key=key; this.clearable=clearable;
        }
    }
    private static final int[] ROW = {R.id.row1,R.id.row2,R.id.row3,R.id.row4};
    private static final int[] TITLE = {R.id.title1,R.id.title2,R.id.title3,R.id.title4};
    private static final int[] DETAIL = {R.id.detail1,R.id.detail2,R.id.detail3,R.id.detail4};
    private static List<Row> live = Collections.emptyList();
    private static boolean demo;
    private static final Map<Integer,String> expanded = new HashMap<>();
    private static final String EXPAND = "com.messagespotlight.app.EXPAND_WIDGET";
    private static final String CLOSE = "com.messagespotlight.app.CLOSE_WIDGET";
    private static final String CLEAR = "com.messagespotlight.app.CLEAR_WIDGET_ALERT";
    private static final Set<String> demoCleared = new HashSet<>();
    private static PendingIntent clearAction(Context c,int id,Row row) {
        Intent intent = new Intent(c,SpotlightWidget.class).setAction(CLEAR)
                .setData(Uri.parse("spotlight://widget/"+id+"/clear"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
                .putExtra("key",row.key).putExtra("when",row.time).putExtra("demo",demo);
        return PendingIntent.getBroadcast(c,id*31+12,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent previewAction(Context c,int id,int slot,String action,String key) {
        Intent intent = new Intent(c,SpotlightWidget.class).setAction(action)
                .setData(Uri.parse("spotlight://widget/"+id+"/"+slot))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("key",key);
        return PendingIntent.getBroadcast(c, id*31+slot,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    @Override public void onReceive(Context c,Intent intent) {
        String action = intent.getAction();
        if (EXPAND.equals(action) || CLOSE.equals(action) || CLEAR.equals(action)) {
            AppWidgetManager manager = AppWidgetManager.getInstance(c);
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
            boolean known=false;
            for(int own:manager.getAppWidgetIds(new ComponentName(c,SpotlightWidget.class))) if(own==id) known=true;
            if (!known) return;
            if (CLEAR.equals(action)) {
                String key=intent.getStringExtra("key");
                if (key==null || !key.equals(expanded.get(id)) || intent.getBooleanExtra("demo",false)!=demo) return;
                if(demo) {
                    demoCleared.add(key);
                    expanded.remove(id);
                    updateAll(c);
                    return;
                }
                long time=intent.getLongExtra("when",-1);
                for(Row row:currentRows(c)) if(key.equals(row.key) && row.time==time) {
                    if(SpotlightListener.requestDismiss(Collections.singletonList(row))==0)
                        Toast.makeText(c,"Alert could not be cleared",Toast.LENGTH_SHORT).show();
                    return; // callback confirms removal; only then collapse
                }
                return;
            }
            if (EXPAND.equals(action)) expanded.put(id,intent.getStringExtra("key"));
            else expanded.remove(id);
            render(c,manager,id);
            return;
        }
        super.onReceive(c,intent);
    }
    @Override public void onDeleted(Context c,int[] ids) {
        for(int id:ids) expanded.remove(id);
        super.onDeleted(c,ids);
    }
    private static void showExpanded(Context c, AppWidgetManager manager,int id,Row row,boolean translucent,PendingIntent settings) {
        RemoteViews v=new RemoteViews(c.getPackageName(),translucent?R.layout.spotlight_widget_preview_translucent:R.layout.spotlight_widget_preview);
        String time=DateFormat.getTimeFormat(c).format(new Date(row.time));
        String detail=row.detail;
        if (demo) detail = row.detail+" — This is a sample preview.";
        else if ("New notification".equals(detail) || "New message notification".equals(detail)) detail="Preview hidden or unavailable. Open the original app for details.";
        v.setTextViewText(R.id.preview_title,row.title+" · "+time);
        v.setTextViewText(R.id.preview_body,detail);
        v.setOnClickPendingIntent(R.id.preview_close,previewAction(c,id,10,CLOSE,""));
        Intent read=new Intent(c,AlertListActivity.class).setData(Uri.parse("spotlight://widget/"+id+"/read")).putExtra("focus_key",row.key);
        PendingIntent more = demo?settings:PendingIntent.getActivity(c,id*31+11,read,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.preview_more,more);
        v.setOnClickPendingIntent(R.id.preview_body,more);
        v.setOnClickPendingIntent(R.id.preview_open,row.action==null?settings:row.action);
        v.setViewVisibility(R.id.preview_clear,row.clearable?View.VISIBLE:View.GONE);
        v.setOnClickPendingIntent(R.id.preview_clear,clearAction(c,id,row));
        manager.updateAppWidget(id,v);
    }

    static List<Row> currentRows(Context c) {
        if (!Spotlight.prefs(c).getBoolean("widget_enabled",false) || !SpotlightListener.connected) return Collections.emptyList();
        return new ArrayList<>(live);
    }
    static void setLive(Context c, List<Row> rows) {
        live = new ArrayList<>(rows);
        updateAll(c);
    }
    static void showDemo(Context c, boolean show) {
        demo = show;
        demoCleared.clear();
        expanded.clear();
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
        PendingIntent inbox = PendingIntent.getActivity(c, 471, new Intent(c,AlertListActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        List<Row> rows = live;
        SharedPreferences prefs = Spotlight.prefs(c);
        boolean enabled = prefs.getBoolean("widget_enabled",false);
        boolean allApps = prefs.getBoolean("widget_all_apps",false);
        boolean twoColumns = prefs.getBoolean("widget_two_columns",true);
        boolean compact = twoColumns || prefs.getBoolean("widget_compact",true);
        boolean showHeader = prefs.getBoolean("widget_header",true);
        boolean translucent = prefs.getBoolean("widget_translucent",true);
        boolean tapPreview = prefs.getBoolean("widget_tap_preview",true);
        if (demo) {
            rows = Arrays.asList(
                new Row("Text message","Sample from Alex",System.currentTimeMillis(),settings),
                new Row("Discord DM","Sample from Jamie",System.currentTimeMillis()-60000,settings),
                allApps ? new Row("Gmail","Sample email",System.currentTimeMillis()-120000,settings,"",true,"sample:gmail") : new Row("Text message","Sample from Morgan",System.currentTimeMillis()-120000,settings),
                allApps ? new Row("Calendar","Sample reminder",System.currentTimeMillis()-180000,settings,"",true,"sample:calendar") : new Row("Discord DM","Sample from Riley",System.currentTimeMillis()-180000,settings));
            rows = new ArrayList<>(rows);
            rows.removeIf(row->demoCleared.contains(row.key));
        } else if (!enabled || !SpotlightListener.connected) rows = Collections.emptyList();
        String focus = expanded.get(id);
        if (tapPreview && focus != null) {
            for(Row row:rows) if(focus.equals(row.key)) {
                showExpanded(c,manager,id,row,translucent,settings);
                return;
            }
        }
        expanded.remove(id);
        int height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        // Some hosts don't report dimensions; use two rows in small sizes and four when expanded.
        int headerSpace = showHeader ? 24 : 8;
        int rowsThatFit = height > 0 ? Math.max(1,(height-headerSpace)/(compact?32:53)) : 4;
        int max = Math.min(4,rowsThatFit*(twoColumns?2:1));
        int count = Math.min(max, rows.size());
        if (rows.isEmpty() && (demo || (enabled && SpotlightListener.connected))) translucent = true;
        int layout = twoColumns ? (translucent ? R.layout.spotlight_widget_grid_translucent : R.layout.spotlight_widget_grid)
                : compact ? (translucent ? R.layout.spotlight_widget_compact_translucent : R.layout.spotlight_widget_compact)
                : (translucent ? R.layout.spotlight_widget_translucent : R.layout.spotlight_widget);
        RemoteViews v = new RemoteViews(c.getPackageName(),layout);
        v.setTextViewText(R.id.widget_header,(demo?"Sample alerts":allApps?"Alerts":"Messages") + (rows.isEmpty()?"":" · "+ count +"/"+rows.size()));
        boolean emptyLive = rows.isEmpty() && (demo || (enabled && SpotlightListener.connected));
        v.setViewVisibility(R.id.widget_header,(!emptyLive && (showHeader || rows.size()>count))?View.VISIBLE:View.GONE);
        if (twoColumns) {
            v.setViewVisibility(R.id.grid_line1,count>0?View.VISIBLE:View.GONE);
            v.setViewVisibility(R.id.grid_line2,count>2?View.VISIBLE:View.GONE);
        }
        v.setOnClickPendingIntent(R.id.widget_header,demo?settings:inbox);
        v.setViewVisibility(R.id.widget_empty,count==0 && !emptyLive ? View.VISIBLE:View.GONE);
        String empty = !enabled ? "Tap to enable live messages" : !SpotlightListener.connected ? "Tap to check notification access" : "No new alerts";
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
                String source = row.other ? row.title : row.title.equals("Text message") ? "Text" : (twoColumns ? "DM" : "Discord");
                String description = (row.detail.equals("New message notification") || row.detail.equals("New notification")) ? time : row.detail.replaceFirst("^Sample from ","");
                v.setTextViewText(TITLE[i],source + " · " + description);
                v.setTextViewText(DETAIL[i],"");
                v.setViewVisibility(DETAIL[i],View.GONE);
            } else {
                v.setTextViewText(TITLE[i],row.title + " · " + time);
                v.setTextViewText(DETAIL[i],row.detail);
                v.setViewVisibility(DETAIL[i],View.VISIBLE);
            }
            v.setContentDescription(ROW[i],row.title + " · " + time + " · " + row.detail);
            v.setOnClickPendingIntent(ROW[i],tapPreview?previewAction(c,id,i,EXPAND,row.key):(row.action==null?settings:row.action));
        }
        manager.updateAppWidget(id,v);
    }
}
