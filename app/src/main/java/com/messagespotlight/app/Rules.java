package com.messagespotlight.app;

import java.util.Locale;

final class Rules {
    enum Kind { DISCORD, TEXT, OTHER, NONE }
    static final String DISCORD = "com.discord";
    static final String GOOGLE_SMS = "com.google.android.apps.messaging";
    static final String SAMSUNG_SMS = "com.samsung.android.messaging";

    static boolean smsPackage(String pkg, String defaultSms) {
        return GOOGLE_SMS.equals(pkg) || SAMSUNG_SMS.equals(pkg)
                || (defaultSms != null && !defaultSms.isEmpty() && defaultSms.equals(pkg));
    }
    static boolean matchesCustom(String channel, String custom) {
        if (channel == null || custom == null) return false;
        for (String id : custom.split("[,\\n]")) {
            if (!id.trim().isEmpty() && id.trim().equals(channel)) return true;
        }
        return false;
    }
    static boolean canDismiss(boolean captured,long expected,long capturedWhen,long actualWhen,
                              boolean clearable,boolean secret,boolean protectedType) {
        return captured && expected==capturedWhen && expected==actualWhen
                && clearable && !secret && !protectedType;
    }

    static boolean eligibleOther(String pkg, String self, boolean summary, boolean ongoing,
                                 boolean secret, boolean clearable, boolean silent, boolean includeSilent,
                                 boolean includeDiscordServer) {
        if (pkg == null || pkg.isEmpty() || pkg.equals(self) || "android".equals(pkg)) return false;
        if (summary || ongoing || secret || !clearable || (silent && !includeSilent)) return false;
        return !DISCORD.equals(pkg) || includeDiscordServer;
    }

    static Kind classify(String pkg, String defaultSms, String channel, String channelName,
                         String category, boolean summary, boolean ongoing, boolean secret,
                         String discordCustom, String smsCustom) {
        if (summary || ongoing || secret) return Kind.NONE;
        if (DISCORD.equals(pkg)) {
            String normalized = channelName == null ? "" : channelName.trim().toLowerCase(Locale.ROOT);
            if ("directMessages".equals(channel) || "direct messages".equals(normalized)
                    || matchesCustom(channel, discordCustom)) return Kind.DISCORD;
            return Kind.NONE;
        }
        if (smsPackage(pkg, defaultSms) && ("msg".equals(category) || matchesCustom(channel, smsCustom)))
            return Kind.TEXT;
        return Kind.NONE;
    }
}
