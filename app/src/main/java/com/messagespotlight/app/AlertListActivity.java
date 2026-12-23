package com.messagespotlight.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.text.format.DateFormat;
import android.view.WindowInsets;
import android.widget.*;
import java.util.*;

public class AlertListActivity extends Activity {
    private LinearLayout list;
    private TextView heading;
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);
        list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(18),dp(12),dp(18),dp(18));
        scroll.addView(list);
        if(Build.VERSION.SDK_INT>=30) scroll.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars());
            scroll.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return i;
        });
        setContentView(scroll);
    }
    @Override public void onResume() { super.onResume(); draw(); }
    private TextView text(String value,int size) {
        TextView t=new TextView(this); t.setText(value);t.setTextSize(size);t.setTextColor(Color.rgb(47,26,40));t.setPadding(0,dp(6),0,dp(6));return t;
    }
    private Button button(String title,Runnable action) {
        Button b=new Button(this); b.setAllCaps(false);b.setText(title);b.setMinHeight(dp(48));b.setOnClickListener(v->action.run());return b;
    }
    private void clear(List<SpotlightWidget.Row> rows) {
        int count=SpotlightListener.requestDismiss(rows);
        Toast.makeText(this,count>0?"Dismissal requested for "+count+" alert(s).":"No clearable alerts selected.",Toast.LENGTH_SHORT).show();
        new Handler(Looper.getMainLooper()).postDelayed(()->{if(!isFinishing()&&!isDestroyed())draw();},400);
    }
    private void draw() {
        list.removeAllViews();
        List<SpotlightWidget.Row> rows=SpotlightWidget.currentRows(this);
        String focus=getIntent().getStringExtra("focus_key");
        if(focus!=null) {
            List<SpotlightWidget.Row> filtered=new ArrayList<>();
            for(SpotlightWidget.Row row:rows) if(focus.equals(row.key)) filtered.add(row);
            rows=filtered;
        }
        heading=text(focus==null?"Active alerts · "+rows.size():"Alert preview",26);
        heading.setTypeface(null,android.graphics.Typeface.BOLD);
        list.addView(heading);
        list.addView(button("Refresh alerts",this::draw));
        if(focus!=null)list.addView(button("View all alerts",()->{getIntent().removeExtra("focus_key");draw();}));
        list.addView(button("Settings",()->startActivity(new Intent(this,MainActivity.class))));
        if(focus==null && !rows.isEmpty()) {
            List<SpotlightWidget.Row> snapshot=new ArrayList<>(rows);
            list.addView(button("Clear all Spotlight alerts",()->new AlertDialog.Builder(this)
                .setTitle("Clear captured alerts?")
                .setMessage("Dismisses the original clearable notifications captured by Spotlight. It does not delete messages or clear notifications outside this list.")
                .setNegativeButton("Cancel",null).setPositiveButton("Clear alerts",(d,w)->clear(snapshot)).show()));
        }
        list.addView(text("New alerts captured by Spotlight while enabled. Tap an alert to open its original app.",16));
        if(rows.isEmpty())list.addView(text("No active widget alerts. Send a fresh notification.",18));
        for(SpotlightWidget.Row row:rows) {
            TextView title=text(row.title+" · "+ DateFormat.getTimeFormat(this).format(new Date(row.time)),18);
            title.setTypeface(null,android.graphics.Typeface.BOLD);list.addView(title);
            list.addView(text(row.detail,16));
            list.addView(button("Open "+row.title,()->{
                if(row.action!=null)try{row.action.send();}catch(PendingIntent.CanceledException ex){
                    Toast.makeText(this,"Original alert is no longer available.",Toast.LENGTH_SHORT).show();
                }
            }));
            if(row.clearable)list.addView(button("Clear this notification",()->clear(Collections.singletonList(row))));
            if(row.other && !row.pkg.isEmpty())list.addView(button("Exclude "+row.title+" from widget",()->{
                new AlertDialog.Builder(this).setTitle("Exclude "+row.title+"?")
                    .setMessage("Future alerts from this app will stay out of Spotlight only. Original notifications are unchanged. Reset exclusions in settings.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Exclude",(d,w)->{
                        SharedPreferences p=Spotlight.prefs(this);
                        Set<String> excluded=new HashSet<>(p.getStringSet("widget_excluded",Collections.emptySet()));
                        excluded.add(row.pkg);p.edit().putStringSet("widget_excluded",excluded).apply();draw();
                    }).show();
            }));
        }
    }
}
