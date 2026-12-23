package com.messagespotlight.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;

public class MainActivity extends Activity {
    private LinearLayout layout;
    private TextView status, diagnostics;
    private SharedPreferences prefs;
    private final int ink = Color.rgb(47, 26, 40);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Spotlight.prefs(this);
        Spotlight.channels(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int d = dp(20);
        layout.setPadding(d,d,d,d);
        scroll.addView(layout);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars());
                scroll.setPadding(i.left,i.top,i.right,i.bottom);
            }
            return insets;
        });
        setContentView(scroll);
        heading("Message Spotlight", 30);
        body("Find your personal messages without digging through server alerts.");
        status = body("");
        heading("Permissions", 22);
        button("1. Allow notification access", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button("2. Allow Spotlight notifications", () -> {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
            else openSettings();
        });
        body("Notification access is broad. Spotlight processes eligible alerts from your chosen sources, never dismisses originals unless you explicitly tap Clear, and has no internet permission.");
        heading("Floating banners while unlocked", 22);
        body("Optional: show compact Spotlight alerts above other apps when the screen is on and unlocked. Android requires separate permission. Original app notification banners may still appear.");
        button("Allow display over other apps", () -> {
            try {startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
            catch (ActivityNotFoundException ex){Toast.makeText(this,"Open Special app access → Display over other apps in Settings.",Toast.LENGTH_LONG).show();}
        });
        toggle("Enable floating banners", "banner_enabled", false);
        toggle("Show message previews in floating banners", "banner_preview", false);
        body("Banner previews may be visible to anyone looking at the screen. They are independent of lock-screen preview settings. Banners follow live widget source filters and do not appear for silent or Do Not Disturb-suppressed alerts.");
        body("Banner display duration");
        Spinner duration = new Spinner(this);
        String[] choices={"12 seconds","30 seconds","Until I hide it"};
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        duration.setAdapter(adapter);
        int secs=prefs.getInt("banner_seconds",12);
        duration.setSelection(secs==0?2:secs==30?1:0);
        duration.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,View view,int position,long id){
                int value=position==2?0:position==1?30:12;
                if(prefs.getInt("banner_seconds",12)!=value)prefs.edit().putInt("banner_seconds",value).apply();
            }
            public void onNothingSelected(AdapterView<?> parent){}
        });
        layout.addView(duration);
        button("Send sample floating banner", () -> FloatingBanners.test(this));
        heading("Lock screen widget", 22);
        body("One UI grouped our test notifications. This widget renders separate rows instead. Add it with Samsung Good Lock → LockStar → App widgets, if supported.");
        toggle("Enable live message widget", "widget_enabled", false);
        toggle("Show alerts from all apps", "widget_all_apps", false);
        toggle("Keep texts and DMs first", "widget_priority", true);
        toggle("Include Discord server alerts in all-apps mode", "widget_discord_servers", false);
        toggle("Include silent alerts from other apps", "widget_include_silent", false);
        body("All-apps mode shows normal dismissible alerts from other apps in the widget only. Ongoing, summary, secret and Spotlight alerts are excluded. Original notifications are unchanged.");
        body("Other apps may include sensitive information. By default only the app name and time are shown. Enabling other-app previews can reveal contents to anyone on the locked screen.");
        toggle("Show other app notification previews", "widget_other_preview", false);
        button("Open all active widget alerts", () -> startActivity(new Intent(this,AlertListActivity.class)));
        button("Reset excluded apps", () -> {
            prefs.edit().remove("widget_excluded").apply();
            Toast.makeText(this,"Excluded apps restored for new alerts.",Toast.LENGTH_SHORT).show();
        });
        toggle("Two-column widget layout", "widget_two_columns", true);
        toggle("Compact one-line widget rows", "widget_compact", true);
        toggle("Show widget heading", "widget_header", true);
        toggle("Tap cards to expand preview", "widget_tap_preview", true);
        body("Tap an alert to replace the grid with its preview. Close returns to the grid; Open goes to the original alert. More opens the full available preview in Spotlight. Clear dismisses that original notification; use the full alert list to clear all captured alerts. If previews are off, content stays hidden.");
        toggle("Translucent widget cards", "widget_translucent", true);
        body("Two columns use one line per card. Turn off two columns to choose compact or detailed single-column cards. Turn off the heading for a shorter widget; it still shows a count when cards do not fit. Resize or move it in LockStar.");
        body("Privacy: widget previews may be visible to anyone on the locked screen, independently of normal notification privacy. Leave this off if you keep messages private.");
        toggle("Show sender and message in widget", "widget_preview", false);
        button("Show four sample widget rows", () -> {
            SpotlightWidget.showDemo(this,true);
            Toast.makeText(this,"Sample widget rows ready. Add the widget via LockStar.",Toast.LENGTH_LONG).show();
        });
        button("Return widget to live messages", () -> SpotlightWidget.showDemo(this,false));
        heading("Choose messages", 22);
        toggle("Enable Message Spotlight", "enabled", false);
        toggle("Discord direct messages", "dm", true);
        toggle("Text messages (Google / Samsung / default SMS)", "sms", true);
        toggle("Individual cards (experimental)", "individual", false);
        body("Off: one dedicated card per message type. On: try a card per original notification. Samsung may still bundle Spotlight cards.");
        toggle("Include private message previews", "preview", false);
        body("Off by default. If enabled, previews are held in memory and Android lock-screen privacy still applies. Never mirrors secret notifications.");
        heading("Test on your phone", 22);
        button("Send two sample message cards", () -> test(2));
        button("Send four sample message cards", () -> test(4));
        button("Clear sample cards", this::clearTests);
        button("Spotlight notification settings", this::openSettings);
        body("Test alerts are samples, not real messages. Lock the phone after sending them. Four cards test separate group IDs, as Individual cards mode does.");
        heading("Advanced channel matching", 22);
        body("If a real DM or text is missed, check the recent channel IDs below. Add only an ID you have verified belongs to that message type. Separate multiple IDs with commas.");
        EditText dm = field("Extra Discord DM channel IDs", "dm_custom");
        EditText sms = field("Extra text channel IDs", "sms_custom");
        button("Save channel IDs", () -> {
            prefs.edit().putString("dm_custom", dm.getText().toString().trim())
                    .putString("sms_custom", sms.getText().toString().trim()).apply();
            Toast.makeText(this, "Saved. Send a new test message.", Toast.LENGTH_SHORT).show();
        });
        diagnostics = body("");
        button("Refresh connection and channel info", this::refresh);
        body("Channel diagnostics are temporary and contain IDs and channel names, not message bodies. Android or Discord can reuse an original card; Spotlight cannot recover individual messages that never arrived as individual notifications.");
    }
    @Override public void onResume() { super.onResume(); if (status != null) refresh(); }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        super.onRequestPermissionsResult(r,p,g); refresh();
    }
    private void refresh() {
        status.setText("Listener: " + (SpotlightListener.connected ? "connected" : "not connected")
                + "\nNotifications: " + (Spotlight.allowed(this) ? "allowed" : "not allowed")
                + "\nMirroring: " + (prefs.getBoolean("enabled", false) ? "on" : "off")
                + "\nOverlay permission: " + (Settings.canDrawOverlays(this) ? "allowed" : "not allowed"));
        StringBuilder b = new StringBuilder("Recently observed channels:\n");
        if (SpotlightListener.observed.isEmpty()) b.append("None yet. Send a real message and refresh.");
        for(String s : SpotlightListener.observed) b.append(s).append('\n');
        diagnostics.setText(b.toString());
    }
    private void openSettings() {
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }
    private void test(int count) {
        if (!Spotlight.allowed(this)) {
            Toast.makeText(this,"Allow Spotlight notifications first.",Toast.LENGTH_LONG).show(); return;
        }
        clearTests();
        PendingIntent p = PendingIntent.getActivity(this, 900, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        for (int i=0;i<count;i++) {
            Rules.Kind kind = i%2==0 ? Rules.Kind.DISCORD : Rules.Kind.TEXT;
            Spotlight.manager(this).notify(Spotlight.TEST_TAG, 900+i,
                Spotlight.create(this, kind, "Sample message " + (i+1), "TEST ONLY — no real message.", 1, System.currentTimeMillis(), p, count == 4 ? "sample-group-" + i : null));
        }
        Toast.makeText(this,"Samples sent. Lock your phone to inspect.",Toast.LENGTH_LONG).show();
    }
    private void clearTests() {
        for (int i=0;i<4;i++) Spotlight.manager(this).cancel(Spotlight.TEST_TAG,900+i);
    }
    private int dp(int v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private TextView body(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextColor(ink); t.setTextSize(17); t.setPadding(0,dp(5),0,dp(10)); layout.addView(t); return t;
    }
    private void heading(String s, int size) {
        TextView t = new TextView(this); t.setText(s); t.setTextColor(ink); t.setTextSize(size); t.setTypeface(null, Typeface.BOLD); t.setPadding(0,dp(15),0,dp(6)); layout.addView(t);
    }
    private void button(String label, Runnable action) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(17); b.setMinHeight(dp(52)); b.setOnClickListener(v -> action.run()); layout.addView(b);
    }
    private void toggle(String label, String key, boolean def) {
        Switch w = new Switch(this); w.setText(label); w.setTextColor(ink); w.setTextSize(17); w.setMinHeight(dp(58));
        w.setChecked(prefs.getBoolean(key, def)); w.setOnCheckedChangeListener((v,on) -> {prefs.edit().putBoolean(key,on).apply(); SpotlightWidget.updateAll(this); if (key.startsWith("banner_")) FloatingBanners.reconcile(this); if (status != null && diagnostics != null) refresh();});
        layout.addView(w);
    }
    private EditText field(String label,String key) {
        body(label);
        EditText e = new EditText(this); e.setTextSize(17); e.setTextColor(ink); e.setText(prefs.getString(key,"")); e.setSingleLine(false); e.setMinHeight(dp(52)); layout.addView(e); return e;
    }
}
