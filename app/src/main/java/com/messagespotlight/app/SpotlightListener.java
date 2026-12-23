package com.messagespotlight.app;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.provider.Telephony;
import android.service.notification.*;
import java.util.*;

public class SpotlightListener extends NotificationListenerService {
    static volatile boolean connected;
    private static SpotlightListener instance;
    // Only dismiss explicitly selected keys that are still present, still clearable, and
    // match the notification generation rendered in Spotlight. Never call cancelAllNotifications.
    static int requestDismiss(Collection<SpotlightWidget.Row> selected) {
        SpotlightListener service = instance;
        if (!connected || service == null || service.prefs == null
                || !service.prefs.getBoolean("widget_enabled",false) || selected.isEmpty()) return 0;
        Map<String,Long> requested = new HashMap<>();
        for (SpotlightWidget.Row row:selected) if(row.clearable) requested.put(row.key,row.time);
        if(requested.isEmpty()) return 0;
        try {
            StatusBarNotification[] current = service.getActiveNotifications(requested.keySet().toArray(new String[0]));
            ArrayList<String> keys = new ArrayList<>();
            if(current != null) for(StatusBarNotification sbn: current) {
                Entry e = service.active.get(sbn.getKey());
                Long expected = requested.get(sbn.getKey());
                Notification n = sbn.getNotification();
                if(expected != null && Rules.canDismiss(e != null,expected.longValue(),e==null?-1:e.time,sbn.getPostTime(),
                        sbn.isClearable(),n.visibility==Notification.VISIBILITY_SECRET,
                        (n.flags & (Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT|Notification.FLAG_FOREGROUND_SERVICE)) != 0))
                    keys.add(sbn.getKey());
            }
            if(!keys.isEmpty()) service.cancelNotifications(keys.toArray(new String[0]));
            // System onNotificationRemoved confirms the dismissal and updates Spotlight.
            return keys.size();
        } catch (SecurityException | IllegalStateException ex) { return 0; }
    }
    // Metadata only, in memory. No message history or log uploads.
    static final LinkedHashSet<String> observed = new LinkedHashSet<>();
    private final Map<String, Entry> active = new LinkedHashMap<>();
    private SharedPreferences prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener change = (p, k) -> {
        if (k != null && k.startsWith("banner_")) FloatingBanners.reconcile(this);
        else if ("widget_compact".equals(k) || "widget_translucent".equals(k) || "widget_two_columns".equals(k) || "widget_header".equals(k) || "widget_tap_preview".equals(k)) SpotlightWidget.updateAll(this);
        else if ("widget_priority".equals(k)) refreshWidget();
        else if ("widget_excluded".equals(k)) {
            Set<String> excluded = p.getStringSet("widget_excluded",Collections.emptySet());
            active.values().removeIf(e->{
                boolean match=e.kind==Rules.Kind.OTHER && excluded.contains(e.pkg);
                if(match)FloatingBanners.remove(this,e.key);
                return match;
            });
            refreshWidget();
        }
        else if (!"".equals(k)) reset();
    };

    private static final class Entry {
        String key, pkg, line, detail, widgetDetail, widgetTitle; Rules.Kind kind; long time; boolean clearable; PendingIntent action;
    }
    @Override public void onListenerConnected() {
        instance = this;
        connected = true;
        Spotlight.channels(this);
        prefs = Spotlight.prefs(this);
        prefs.registerOnSharedPreferenceChangeListener(change);
        reset(); // future messages only; do not reconstruct older notifications
    }
    @Override public void onListenerDisconnected() {
        if (instance == this) instance = null;
        connected = false;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(change);
        reset();
    }
    @Override public void onDestroy() {
        if (instance == this) instance = null;
        connected = false;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(change);
        reset();
        super.onDestroy();
    }
    private void reset() {
        FloatingBanners.hideAll(this);
        active.clear();
        SpotlightWidget.setLive(this,Collections.emptyList());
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
        boolean messageApp = Rules.DISCORD.equals(pkg) || Rules.smsPackage(pkg, sms);
        boolean mirror = prefs.getBoolean("enabled", false) && Spotlight.allowed(this);
        boolean widget = prefs.getBoolean("widget_enabled", false);
        boolean allApps = widget && prefs.getBoolean("widget_all_apps",false);
        if ((!mirror && !widget) || getPackageName().equals(pkg) || (!messageApp && !allApps)) return;
        Notification n = sbn.getNotification();
        String channel = n.getChannelId(), name = "";
        Ranking rank = new Ranking();
        boolean ranked = rankingMap != null && rankingMap.getRanking(sbn.getKey(), rank);
        if (ranked && rank.getChannel() != null)
            name = safe(rank.getChannel().getName());
        boolean summary = (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0;
        boolean ongoing = (n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0;
        boolean secret = n.visibility == Notification.VISIBILITY_SECRET || (ranked && rank.getChannel() != null && rank.getChannel().getLockscreenVisibility() == Notification.VISIBILITY_SECRET);
        if (messageApp && !summary) {
            observed.add((Rules.DISCORD.equals(pkg) ? "Discord" : "Texts") + ": " + channel + " (" + name + "), category=" + n.category);
            while (observed.size() > 15) observed.remove(observed.iterator().next());
        }
        Rules.Kind kind = Rules.classify(pkg, sms, channel, name, n.category, summary, ongoing,
                secret,
                prefs.getString("dm_custom", ""), prefs.getString("sms_custom", ""));
        if ((kind == Rules.Kind.DISCORD && !prefs.getBoolean("dm", true))
                || (kind == Rules.Kind.TEXT && !prefs.getBoolean("sms", true))) {
            remove(sbn.getKey()); return;
        }
        if (kind == Rules.Kind.NONE) {
            boolean silent = ranked && rank.getImportance() < NotificationManager.IMPORTANCE_DEFAULT;
            if (!allApps || !Rules.eligibleOther(pkg,getPackageName(),summary,ongoing,secret,sbn.isClearable(),silent,
                    prefs.getBoolean("widget_include_silent",false),prefs.getBoolean("widget_discord_servers",false))
                    || prefs.getStringSet("widget_excluded",Collections.emptySet()).contains(pkg)) {
                remove(sbn.getKey()); return;
            }
            kind = Rules.Kind.OTHER;
        }
        Entry e = new Entry();
        e.key = sbn.getKey(); e.pkg = pkg; e.kind = kind; e.time = sbn.getPostTime(); e.clearable = sbn.isClearable();
        e.widgetTitle = kind == Rules.Kind.OTHER ? Spotlight.appLabel(this,pkg) : Spotlight.title(kind);
        e.action = n.contentIntent != null ? n.contentIntent : Spotlight.fallback(this, pkg, e.key.hashCode());
        if (kind != Rules.Kind.OTHER && mirror && prefs.getBoolean("preview", false)) {
            Bundle extras = n.extras;
            if (extras != null) {
                String title = safe(extras.getCharSequence(Notification.EXTRA_TITLE));
                String text = safe(extras.getCharSequence(Notification.EXTRA_TEXT));
                e.line = title.isEmpty() ? text : title;
                e.detail = title.isEmpty() ? text : title + (text.isEmpty() ? "" : " — " + text);
            }
        }
        if (widget && (kind == Rules.Kind.OTHER ? prefs.getBoolean("widget_other_preview", false) : prefs.getBoolean("widget_preview", false))) {
            Bundle extras = n.extras;
            if (extras != null) {
                String title = safe(extras.getCharSequence(Notification.EXTRA_TITLE));
                String body = safe(extras.getCharSequence(Notification.EXTRA_TEXT));
                e.widgetDetail = title.isEmpty() ? body : title + (body.isEmpty() ? "" : " — " + body);
            }
        }
        Entry previous = active.get(e.key);
        if (previous != null && previous.kind != e.kind) remove(e.key);
        active.remove(e.key);
        active.put(e.key, e);
        if (widget) refreshWidget();
        if (widget && ranked && rank.getImportance()>=NotificationManager.IMPORTANCE_DEFAULT
                && rank.matchesInterruptionFilter() && (previous==null || previous.time!=e.time)) {
            String detail = kind==Rules.Kind.OTHER?"New notification":"New message notification";
            if (prefs.getBoolean("banner_enabled",false) && prefs.getBoolean("banner_preview",false) && FloatingBanners.canShow(this)) {
                Bundle extras=n.extras;
                if(extras!=null) {
                    String title=safe(extras.getCharSequence(Notification.EXTRA_TITLE));
                    String text=safe(extras.getCharSequence(Notification.EXTRA_TEXT));
                    String value=title.isEmpty()?text:title+(text.isEmpty()?"":" — "+text);
                    if(!value.isEmpty())detail=value;
                }
            }
            FloatingBanners.offer(this,new SpotlightWidget.Row(e.widgetTitle,detail,e.time,e.action,e.pkg,e.kind==Rules.Kind.OTHER,e.key,e.clearable));
        }
        if (mirror && e.kind != Rules.Kind.OTHER) publish(e.kind, e, true);
    }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null) remove(sbn.getKey());
    }
    private void remove(String key) {
        FloatingBanners.remove(this,key);
        Entry old = active.remove(key);
        if (old == null || prefs == null) return;
        refreshWidget();
        if (old.kind == Rules.Kind.OTHER || !prefs.getBoolean("enabled", false)) return;
        if (prefs.getBoolean("individual", false)) Spotlight.manager(this).cancel(Spotlight.MIRROR_TAG + key, Spotlight.ID);
        else publish(old.kind, null, false);
    }
    private void refreshWidget() {
        List<Entry> items = new ArrayList<>(active.values());
        Collections.reverse(items);
        if (prefs.getBoolean("widget_all_apps",false) && prefs.getBoolean("widget_priority",true))
            items.sort(Comparator.comparingInt(e -> e.kind == Rules.Kind.OTHER ? 1 : 0));
        List<SpotlightWidget.Row> rows = new ArrayList<>();
        if (prefs.getBoolean("widget_enabled", false)) for (Entry e : items) {
            String detail = e.widgetDetail == null || e.widgetDetail.isEmpty() ? (e.kind==Rules.Kind.OTHER?"New notification":"New message notification") : e.widgetDetail;
            rows.add(new SpotlightWidget.Row(e.widgetTitle,detail,e.time,e.action,e.pkg,e.kind==Rules.Kind.OTHER,e.key,e.clearable));
        }
        SpotlightWidget.setLive(this,rows);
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
