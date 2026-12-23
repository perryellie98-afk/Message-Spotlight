package com.messagespotlight.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Small, opt-in, non-focusable overlay; never a replacement for the keyguard. */
final class FloatingBanners {
    private static FloatingBanners singleton;
    private final Context app;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrayDeque<SpotlightWidget.Row> pending=new ArrayDeque<>();
    private SpotlightWidget.Row current;
    private WindowManager windowManager;
    private View banner;
    private boolean expanded;
    private final Runnable timeout=()->advance();
    private final Runnable guard=new Runnable(){
        @Override public void run(){
            if(!canShow(app)){clear();return;}
            if(banner!=null)handler.postDelayed(this,750);
        }
    };
    private FloatingBanners(Context c) {
        app=c.getApplicationContext();
        BroadcastReceiver screen=new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))clear();}
        };
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if(Build.VERSION.SDK_INT>=33)app.registerReceiver(screen,filter,Context.RECEIVER_NOT_EXPORTED);
        else app.registerReceiver(screen,filter);
    }
    private static FloatingBanners get(Context c){if(singleton==null)singleton=new FloatingBanners(c);return singleton;}
    static boolean canShow(Context c) {
        if(!Spotlight.prefs(c).getBoolean("banner_enabled",false)||!Settings.canDrawOverlays(c))return false;
        KeyguardManager keyguard=c.getSystemService(KeyguardManager.class);
        PowerManager power=c.getSystemService(PowerManager.class);
        return keyguard!=null && power!=null && power.isInteractive() && !keyguard.isKeyguardLocked() && !keyguard.isDeviceLocked();
    }
    static void offer(Context c,SpotlightWidget.Row row){
        if(!canShow(c)||!Spotlight.prefs(c).getBoolean("widget_enabled",false))return;
        get(c).enqueue(row);
    }
    static void test(Context c){
        if(!canShow(c)){
            Toast.makeText(c,"Allow display over other apps, enable floating banners, and unlock your phone.",Toast.LENGTH_LONG).show();return;
        }
        PendingIntent action=PendingIntent.getActivity(c,889,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        get(c).enqueue(new SpotlightWidget.Row("Sample banner","This is a fake alert. Expand or clear it to test.",System.currentTimeMillis(),action));
    }
    static void remove(Context c,String key){if(singleton!=null)singleton.removeKey(key);}
    static void reconcile(Context c){if(singleton!=null)singleton.clear();}
    static void hideAll(Context c){if(singleton!=null)singleton.clear();}
    private void enqueue(SpotlightWidget.Row row){
        if(current!=null && current.key.equals(row.key)){
            current=row;draw();return;
        }
        pending.removeIf(r->r.key.equals(row.key));
        if(current==null){current=row;expanded=false;draw();}
        else{
            while(pending.size()>=8)pending.removeFirst();
            pending.addLast(row);
        }
    }
    private void removeKey(String key){
        pending.removeIf(row->row.key.equals(key));
        if(current!=null&&current.key.equals(key))advance();
    }
    private void advance(){
        removeWindow();
        current=null;expanded=false;
        if(!canShow(app)){pending.clear();return;}
        current=pending.pollFirst();
        if(current!=null)draw();
    }
    private void clear(){pending.clear();current=null;expanded=false;removeWindow();}
    private void removeWindow(){
        handler.removeCallbacks(timeout);handler.removeCallbacks(guard);
        if(banner!=null && windowManager!=null)try{windowManager.removeViewImmediate(banner);}catch(IllegalArgumentException|IllegalStateException ignored){}
        banner=null;
    }
    private int dp(Context c,int size){return Math.round(size*c.getResources().getDisplayMetrics().density);}
    private TextView text(Context c,String s,int size,boolean bold){
        TextView t=new TextView(c);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(size);
        if(bold)t.setTypeface(null,Typeface.BOLD);
        return t;
    }
    private TextView action(Context c,String name,Runnable fn){
        TextView b=text(c,name,15,true);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(c,44));
        b.setPadding(dp(c,4),0,dp(c,4),0);b.setClickable(true);b.setFocusable(true);b.setOnClickListener(v->fn.run());
        return b;
    }
    private Context windowContext(){
        if(Build.VERSION.SDK_INT>=30){
            Display display=app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            if(display!=null)return app.createDisplayContext(display).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null);
        }
        return app;
    }
    private void draw(){
        removeWindow();
        if(current==null||!canShow(app)){clear();return;}
        SpotlightWidget.Row row=current;
        try {
            Context c=windowContext();windowManager=c.getSystemService(WindowManager.class);
            LinearLayout card=new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable background=new GradientDrawable();background.setColor(Color.rgb(83,30,56));background.setCornerRadius(dp(c,20));
            card.setBackground(background);card.setPadding(dp(c,12),dp(c,9),dp(c,12),dp(c,3));
            TextView label=text(c,"Spotlight · "+row.title+(pending.isEmpty()?"":" · +"+pending.size()),17,true);
            label.setMaxLines(1);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(label);
            TextView detail=text(c,row.detail,16,false);detail.setMaxLines(expanded?5:1);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
            detail.setPadding(0,dp(c,3),0,dp(c,3));card.addView(detail);
            LinearLayout controls=new LinearLayout(c);controls.setOrientation(LinearLayout.HORIZONTAL);
            controls.addView(action(c,expanded?"Less":"Expand",()->{expanded=!expanded;draw();}),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            controls.addView(action(c,"Open",()->{
                if(row.action!=null)try{row.action.send();}catch(PendingIntent.CanceledException ignored){
                    Toast.makeText(app,"Original alert is no longer available.",Toast.LENGTH_SHORT).show();
                }
                advance();
            }),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            if(row.clearable)controls.addView(action(c,"Clear",()->{
                if(row.key.startsWith("sample:")){advance();return;}
                if(SpotlightListener.requestDismiss(Collections.singletonList(row))==0)
                    Toast.makeText(app,"Alert could not be cleared",Toast.LENGTH_SHORT).show();
            }),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            controls.addView(action(c,"Hide",this::advance),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            card.addView(controls);
            int width=Math.min(c.getResources().getDisplayMetrics().widthPixels-dp(c,24),dp(c,440));
            WindowManager.LayoutParams params=new WindowManager.LayoutParams(Math.max(dp(c,160),width),WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
            params.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;params.y=dp(c,52);
            // The window is only the visible card; no invisible full-screen click target.
            windowManager.addView(card,params);banner=card;
            int seconds=Spotlight.prefs(app).getInt("banner_seconds",12);
            if(seconds>0 && !expanded)handler.postDelayed(timeout,seconds*1000L);
            handler.postDelayed(guard,750);
        } catch (RuntimeException e) {
            // System may block overlays (special screens/permission changes). No bypass.
            clear();
        }
    }
}
