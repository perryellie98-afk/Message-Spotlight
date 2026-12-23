package com.messagespotlight.app;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.provider.Telephony;
import android.service.notification.*;
import java.util.*;

public class SpotlightListener extends NotificationListenerService {
    static volatile boolean connected;
    // Metadata only, in memory. No message history or log uploads.
    static final LinkedHashSet<String> observed = new LinkedHashSet<>();
    private final Map<String, Entry> active = new LinkedHashMap<>();
    private SharedPreferences prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener change = (p, k) -> {
        if (!"".equals(k)) reset();
    };

    private static final class Entry {
        String key, pkg, line, detail; Rules.Kind kind; long time; PendingIntent action;
    }
    @Override public void onListenerConnected() {
        connected = true;
        Spotlight.channels(this);
        prefs = Spotlight.prefs(this);
        prefs.registerOnSharedPreferenceChangeListener(change);
        reset(); // future messages only; do not reconstruct older notifications
    }
    @Override public void onListenerDisconnected() {
        connected = false;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(change);
        reset();
    }
    @Override public void onDestroy() {
        connected = false;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(change);
        super.onDestroy();
    }
    private void reset() {
        active.clear();
        for (StatusBarNotification n : Spotlight.manager(this).getActiveNotifications()) {
            if (n.getTag() != null && n.getTag().startsWith(Spotlight.MIRROR_TAG))
                Spotlight.manager(this).cancel(n.getTag(), n.getId());
        }
    }
    private static String safe(CharSequence s) {
        if (s == null) return "";
        String v = s.toString().replace('\n', ' ').replace('\r', ' ').trim();
        return v.length() > 300 ? v.substring(0, 300) + "…" : v;
    }
    @Override public void onNotificationPosted(StatusBarNotification sbn, RankingMap rankingMap) {
        if (prefs == null || sbn == null || !connected) return;
        String pkg = sbn.getPackageName();
        String sms = Telephony.Sms.getDefaultSmsPackage(this);
        if (!Rules.DISCORD.equals(pkg) && !Rules.smsPackage(pkg, sms)) return;
        Notification n = sbn.getNotification();
        String channel = n.getChannelId(), name = "";
        Ranking rank = new Ranking();
        if (rankingMap != null && rankingMap.getRanking(sbn.getKey(), rank) && rank.getChannel() != null)
            name = safe(rank.getChannel().getName());
        boolean summary = (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0;
        boolean ongoing = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;
        if (!summary) {
            observed.add((Rules.DISCORD.equals(pkg) ? "Discord" : "Texts") + ": " + channel + " (" + name + "), category=" + n.category);
            while (observed.size() > 15) observed.remove(observed.iterator().next());
        }
        Rules.Kind kind = Rules.classify(pkg, sms, channel, name, n.category, summary, ongoing,
                n.visibility == Notification.VISIBILITY_SECRET || (rank.getChannel() != null && rank.getChannel().getLockscreenVisibility() == Notification.VISIBILITY_SECRET),
                prefs.getString("dm_custom", ""), prefs.getString("sms_custom", ""));
        if (!prefs.getBoolean("enabled", false) || !Spotlight.allowed(this)) return;
        if (kind == Rules.Kind.NONE || (kind == Rules.Kind.DISCORD && !prefs.getBoolean("dm", true))
                || (kind == Rules.Kind.TEXT && !prefs.getBoolean("sms", true))) {
            remove(sbn.getKey()); return;
        }
        Entry e = new Entry();
        e.key = sbn.getKey(); e.pkg = pkg; e.kind = kind; e.time = sbn.getPostTime();
        e.action = n.contentIntent != null ? n.contentIntent : Spotlight.fallback(this, pkg, e.key.hashCode());
        if (prefs.getBoolean("preview", false)) {
            Bundle extras = n.extras;
            if (extras != null) {
                String title = safe(extras.getCharSequence(Notification.EXTRA_TITLE));
                String text = safe(extras.getCharSequence(Notification.EXTRA_TEXT));
                e.line = title.isEmpty() ? text : title;
                e.detail = title.isEmpty() ? text : title + (text.isEmpty() ? "" : " — " + text);
            }
        }
        active.remove(e.key);
        active.put(e.key, e);
        publish(e.kind, e, true);
    }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null) remove(sbn.getKey());
    }
    private void remove(String key) {
        Entry old = active.remove(key);
        if (old == null || prefs == null) return;
        if (prefs.getBoolean("individual", false)) Spotlight.manager(this).cancel(Spotlight.MIRROR_TAG + key, Spotlight.ID);
        else publish(old.kind, null, false);
    }
    private boolean displayed(String tag) {
        for (StatusBarNotification n : Spotlight.manager(this).getActiveNotifications())
            if (tag.equals(n.getTag()) && n.getId() == Spotlight.ID) return true;
        return false;
    }
    private void publish(Rules.Kind kind, Entry e, boolean newEvent) {
        if (!Spotlight.allowed(this)) return;
        if (prefs.getBoolean("individual", false)) {
            if (e != null) Spotlight.manager(this).notify(Spotlight.MIRROR_TAG + e.key, Spotlight.ID,
                    Spotlight.create(this, kind, e.line, e.detail, 1, e.time, e.action, Spotlight.MIRROR_TAG + e.key));
            return;
        }
        String tag = Spotlight.MIRROR_TAG + kind;
        List<Entry> items = new ArrayList<>();
        for (Entry item : active.values()) if (item.kind == kind) items.add(item);
        if (items.isEmpty()) { Spotlight.manager(this).cancel(tag, Spotlight.ID); return; }
        if (!newEvent && !displayed(tag)) return;
        Entry latest = items.get(items.size() - 1);
        Spotlight.manager(this).notify(tag, Spotlight.ID,
                Spotlight.create(this, kind, latest.line, latest.detail, items.size(), latest.time, latest.action, null));
    }
}
