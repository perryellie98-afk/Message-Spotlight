package com.messagespotlight.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

final class Spotlight {
    static final String PREFS = "spotlight", DM = "discord_dm", SMS = "text_messages";
    static final String TEST_TAG = "test", MIRROR_TAG = "spotlight:";
    static final int ID = 1;
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    static NotificationManager manager(Context c) { return c.getSystemService(NotificationManager.class); }
    static void channels(Context c) {
        for (String id : new String[]{DM, SMS}) {
            NotificationChannel channel = new NotificationChannel(id, id.equals(DM) ? "Discord direct messages" : "Text messages", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setSound(null, null);
            channel.enableVibration(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            channel.setDescription("Separate message reminders. Original notifications remain unchanged.");
            manager(c).createNotificationChannel(channel);
        }
    }
    static boolean allowed(Context c) {
        return (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                && manager(c).areNotificationsEnabled();
    }
    static String channel(Rules.Kind kind) { return kind == Rules.Kind.DISCORD ? DM : SMS; }
    static String title(Rules.Kind kind) { return kind == Rules.Kind.DISCORD ? "Discord DM" : "Text message"; }
    static String appLabel(Context c, String pkg) {
        try {
            CharSequence label = c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg,0));
            if (label != null && !label.toString().trim().isEmpty()) return label.toString().trim();
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {}
        // Package visibility can hide the friendly label; show a recognizable package name instead.
        return pkg;
    }
    static PendingIntent fallback(Context c, String pkg, int request) {
        Intent launch = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch == null) launch = new Intent(c, MainActivity.class);
        return PendingIntent.getActivity(c, request, launch, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static Notification create(Context c, Rules.Kind kind, String line, String detail,
                               int count, long when, PendingIntent action, String experimentalGroup) {
        String heading = title(kind) + (count > 1 ? " · " + count + " active alerts" : "");
        String hidden = kind == Rules.Kind.DISCORD ? "Direct message received" : "Text message received";
        Notification redacted = new Notification.Builder(c, channel(kind))
                .setSmallIcon(R.drawable.ic_spotlight).setContentTitle(heading)
                .setContentText(hidden).setVisibility(Notification.VISIBILITY_PUBLIC).build();
        Notification.Builder b = new Notification.Builder(c, channel(kind))
                .setSmallIcon(R.drawable.ic_spotlight).setContentTitle(heading)
                .setContentText(line == null || line.isEmpty() ? hidden : line)
                .setWhen(when).setShowWhen(true).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(redacted).setCategory(Notification.CATEGORY_MESSAGE)
                .setOnlyAlertOnce(true).setAutoCancel(true);
        if (detail != null && !detail.isEmpty()) b.setStyle(new Notification.BigTextStyle().bigText(detail));
        if (action != null) b.setContentIntent(action);
        if (experimentalGroup != null) b.setGroup(experimentalGroup);
        return b.build();
    }
}
