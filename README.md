# Message Spotlight v0.7 — Android prototype

**Latest downloads:** [Installable APK v0.7](Message-Spotlight-v0.7.apk?raw=true) · [Source ZIP v0.7](Message-Spotlight-source-v0.7.zip?raw=true)

Previous APK: [v0.6](Message-Spotlight-v0.6.apk?raw=true)

A small native Java Android app to make personal messages easier to notice on the Samsung lock screen. No root, ADB permissions, network access, accessibility service, or SMS read permission. Android 8+ (API 26), targeted at Android 15 / API 35. The v0.1 APK was installed and its sample notifications were tested on a Galaxy. The v0.2 widget successfully displayed four sample rows on the Galaxy lock screen; live message updates remain untested.

## New in v0.7: floating banners while unlocked
Enable **Allow display over other apps** in the app, grant Android's SYSTEM_ALERT_WINDOW permission in Settings, then enable **Floating banners**. Test with **Send sample floating banner**, optionally return to another app during its display. For live banners, keep the live widget enabled; the same app and priority filters determine eligibility. Floating banners only show for new alerting notifications that pass the Android interruption filter, while the screen is on and the device is unlocked. A small labeled, non-focusable overlay provides Expand, Open, Clear and Hide; Hide only closes the banner, Clear requests dismissal of the original notification. The queue holds up to eight waiting alerts, while the widget and full list retain their normal captured alerts. The default timeout is 12 seconds; choose 30 seconds or manual Hide. Expanded banners stay until closed or the source is removed. A separate opt-in preview switch controls message content; previews are off by default. Screen-off or device lock hides and clears banners. Disable banners or revoke the overlay permission any time. Samsung/Android may suppress overlays on sensitive screens, and standard popup notifications can coexist; the app doesn't bypass system protections or control notification permissions of other apps. The overlay has no accessibility or internet access and only its visible card receives touches. Overlay permission is sensitive and must be granted voluntarily. This is compile-tested; actual rendering, supported apps, touch behavior and lifecycle require physical Galaxy testing.

## New in v0.6: dismiss notifications
Tap an alert to expand it, then tap **Clear** to dismiss its original Android notification, allowing the next eligible alert to move into the widget. Android's notification listener API is called only after a deliberate Clear action; Spotlight checks that the selected notification key, post time and clearable status still match, and waits for Android's removal callback before removing it from the live list. This is a notification dismissal, not a message deletion or an explicit mark-as-read operation; individual source apps may react to their own dismissal events. The app's full active-alert list also provides a Clear option per alert and a confirmation-protected Clear all Spotlight alerts option. It only attempts to dismiss the selected, still-clearable captured alerts, never unrelated phone notifications. In demo mode Clear only removes a fake sample. Re-enable sample mode to reset the four samples. No new permission was added. Hardware testing of dismissal through LockStar remains necessary.

## New in v0.5: all-apps mode
A physical Samsung test confirmed v0.4 displayed its four grid samples and a real incoming SMS. Version 0.5 adds an optional, disabled-by-default all-apps mode. Turn on **Enable live message widget** and **Show alerts from all apps**, then **Return widget to live messages**. Ordinary dismissible notifications from other apps now appear as distinct widget cards; ongoing notifications, foreground services, group summaries, secret alerts, Android framework and Spotlight itself are excluded. Other-app silent alerts and Discord server alerts are individually opt-in, and texts and DMs are prioritized by default. Users may turn that priority off. The widget continues to show the latest four (or fewer when resized) and a count when there is overflow. Tap the heading or **Open all active widget alerts** to see the live in-app list; users can exclude individual other apps there, or reset exclusions in settings. Original system notifications are untouched until you explicitly choose Clear in v0.6. Other-app previews are separately opt-in and may expose notification content on the lock screen, including private information; leave them disabled to show app name/time only. Source app labels may fall back to package names under Android package visibility rules. Normal application notifications may arrive grouped at the source and cannot necessarily be split further. This version tracks new eligible alerts after enabling/configuring and does not reconstruct preexisting source alerts. Tap a widget card to temporarily replace the grid with its expanded preview, then Close to collapse, Read more to open its captured detail in Spotlight, or Open app to open the original notification. Preview visibility follows the separate preview switches; private content remains hidden when those are off. The widget host may require unlocking before accepting taps and can clip long content at smaller sizes. All-app capture, preview taps, and live list need device testing. No internet, accessibility, or SMS permission was added. The version uses the same prototype signing certificate.

## New in v0.4: two-column widget
The Galaxy test of v0.3 confirmed that the narrow compact row layout renders, but still covers too much wallpaper. The latest version arranges up to four individual alerts in two columns and two rows, with optional heading and independently adjustable translucent styling. Two columns are on by default. Turn it off for the old compact or detailed single-column layout. If the text clips, widen the widget in LockStar, or switch back to a single column. You can hide the heading except when the active alert count exceeds visible capacity. Physical-device testing of the new grid remains necessary. The APK is signed with the same key as versions 0.1 through 0.3.

## New in v0.3: compact translucent widgets
The Galaxy lock-screen demo showed all four rows individually, but covered the wallpaper. This version adds default compact single-line rows, optional full-height rows, and independent translucent card styling. With live mode enabled and no active alerts, the widget is visually blank. Use the appearance switches in Message Spotlight. If LockStar retains the previous widget size, resize or remove and re-add it. Compact rows show the source and either a time or opt-in preview (which may truncate). The APK uses the same signing key and package as v0.1 and v0.2. New appearance options are compile-tested, but not yet tested on a physical Galaxy.

## New in v0.2: separate widget rows

A physical Galaxy test confirmed that Samsung groups even unique notification group IDs. Instead of overriding SystemUI, version 0.2 adds an Android AppWidget that renders individual notification rows inside the widget itself. Samsung officially documents adding third-party widgets through Good Lock's LockStar module (availability varies by One UI version and device). The new widget can also be used on the home screen.

**Try it:** update using the signed v0.7 APK (same app package and certificate). Open Message Spotlight and tap **Show four sample widget rows**. Install/update Good Lock and LockStar from Samsung's Galaxy Store. In LockStar open the lock-screen editor, tap LockStar / App widgets, choose Message Spotlight — individual messages, resize it to fit (four rows need sufficient height) and save. Lock the phone to inspect. If LockStar doesn't offer the widget, see whether it is available in the home-screen widget picker; this will help distinguish a Samsung host restriction from a widget issue.

When testing live alerts, return the widget to live messages, grant notification access, enable the live widget, and send fresh text/Discord DM notifications. Enable mirrored system notifications separately only if you want duplicate notification reminders. Keep previews off initially. **The widget's separate preview switch can expose message contents on a locked screen, even if the source app's lock-screen notification setting hides previews.** It is opt-in and displays generic labels and times otherwise. The widget has no network permission and stores no message text to disk, but Android/LockStar hosts can cache rendered widget content. Changing message and privacy settings clears the widget's live rows; appearance changes do not. It starts fresh with new notifications. The latest four active notifications are arranged into separate rows when the widget has sufficient space; smaller widgets display fewer. Grouped notifications inside the source app are still not split, and ordinary Samsung cards remain grouped. The sample rows and lock-screen placement worked on a Galaxy; live refresh behavior remains untested.

Samsung widget guidance: https://www.samsung.com/levant/mobile-phone-buying-guide/what-are-widgets/

## Why a separate app?

Android grants explicitly approved NotificationListenerService apps a view of incoming notifications. They can post their own notifications, but cannot rewrite other apps' original cards or instruct Samsung SystemUI to disable grouping. Spotlight publishes its own reminders; Discord and SMS originals remain untouched. Android's automatic grouping and One UI's renderer still apply.

Supported:
- Discord direct message category: channel ID directMessages or English display name "Direct messages". The ID is documented by unofficial Discord protocol documentation and may change; Discord's own support confirms separate categories. Never assume a generic Discord message is a DM.
- Google Messages, Samsung Messages, and the Android default SMS app: message-category notifications (category msg), or verified user-supplied channel IDs.
- Other apps, server messages, calls, ongoing notifications, summaries, and secret notifications are not mirrored.

Default mode maintains **one independent Spotlight card per source type**, with the most recent notification and count of active matching original cards. Counts are not a read receipt. Tap opens the last source notification using its original PendingIntent when available, or launches its source app. In individual mode, each eligible source notification key receives its own mirror and a unique explicit group key. This is an experiment, not a guaranteed way to prevent Android grouping. If the source uses one notification for many messages, Spotlight can't recover notifications that never existed individually.

## Install and test (Samsung)
1. Open the signed APK file on the phone if you are comfortable with sideloaded apps. It is a local prototype, not a Play Store release and not a security-audited app. Do not disable Play Protect or override a malware warning. Samsung Auto Blocker may prevent installation; if so, stop and review the security settings/risk first.
2. Open Message Spotlight. Use the first button to approve notification access for Spotlight. Android may restrict this permission for sideloaded apps; review Google's warning. You are granting broad access. If you decide not to grant it, the app cannot mirror real messages.
3. Allow Spotlight notifications. Keep Discord DMs and texts selected and turn Enable Message Spotlight on. Leave private previews off initially.
4. Send two sample cards, lock the phone, and inspect how One UI displays them. Then send four sample cards to test unique group IDs. These samples require posting permission but not listener access.
5. Clear the sample cards. Ask someone to send a real Discord DM, a server notification, and a text (while the phone is locked and the relevant app isn't foregrounded). A separate Spotlight DM card and Text message card should appear; a server message must not create a Spotlight card.
6. Tap an alert to test opening its source. Dismiss a source notification; its matching mirror should disappear (or the active count should decrease). Swipe away a mirror; the original should remain.
7. Enable Individual cards, then repeat with multiple source notifications. If Samsung still stacks them, switch back to default mode; there is no supported guarantee of unstacking without system modifications.
8. If a real message is missed, reopen Spotlight and Refresh connection and channel info. Confirm the observed channel ID belongs only to that class of messages, paste it into the relevant extra channel IDs setting, save, then send a fresh message. Do not whitelist a shared category that also contains non-message alerts.
9. If previews are wanted, enable that switch and review Spotlight's own lock-screen notification settings. Do not enable if you want sensitive information to remain private.

The channels use normal importance with no sound/vibration by default (adjust through Android settings if desired). Original alerts are untouched, so the tradeoff is duplicate cards. Spotlight won't backfill old notifications after start, process restart, or configuration changes. If it stops mirroring, confirm listener connection and notification permissions. Disable mirroring or revoke notification access to stop it; uninstall to remove the app and its notifications.

## Privacy and limits
Android notification-access permission allows visibility into notifications from many apps. This prototype filters package names immediately; it has no INTERNET permission, no analytics, no external dependencies and does not write message text to disk. By default Spotlight displays generic reminders; optional previews use text exposed by the original notification, held only in RAM by Spotlight and posted to Android's notification system. Android itself may retain its notification history. Original secret notifications are skipped. Redacted public versions hide preview content on a locked device when Android hides sensitive content. A user's Spotlight settings can differ from the original app, so keep previews off if unsure. Android may restrict/redact sensitive text such as OTPs; Spotlight does not bypass that. Channel metadata (including conversation/channel labels) is held temporarily in RAM, and settings store only flags and manually supplied channel IDs.

This is a prototype, not an accessibility-critical or emergency notification replacement. Do not rely on it instead of the original messages, which remain in place. Real-device testing of v0.1 confirmed that One UI still stacks sample notifications. Live widget testing has not occurred. The experimental mode may still group, notifications may come late or be missed, and source pending intents may expire. Widget row clicks and live lock-screen rendering also require real-device testing. The APK is signed using a locally generated prototype key; this v0.7 update uses the same prototype key as previous versions, but future independently signed builds require uninstalling this version first. The private signing key is not distributed. Do not disable device-wide security protections for the prototype.

## Build
Option A: open this directory in Android Studio with SDK 35 and JDK 17+. Sync Gradle (Android Gradle Plugin 8.7.3), then Build > Build Bundle(s) / APK(s) > Build APK(s). There is no Gradle wrapper; use Android Studio's compatible Gradle installation (Gradle 8.9 for AGP 8.7).

Option B: build-local.sh uses official SDK tools directly, without Gradle:
```sh
keytool -genkeypair -keystore debug.jks -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Local Prototype"
ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar" \
BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.0" \
SIGNING_KEYSTORE="$PWD/debug.jks" ./build-local.sh
```
The resulting APK is in build/local/. This debug keystore setup is only for your own test builds; protect keys for release signing.

## Validation
- 35 pure Java classifier and dismissal-guard test cases passed, covering direct messages, server notifications, SMS packages, explicit overrides, ignored summaries/ongoing/secret notifications, and unrelated apps.
- Full Java source compiled against the official SDK 35 android.jar. Resources compiled and linked with aapt2, DEX created with d8, APK aligned and signed. APK Signature Scheme v2/v3 verification succeeded.
- To repeat classifier tests using JDK 17 or later:
```sh
mkdir -p build/test
javac -d build/test app/src/main/java/com/messagespotlight/app/Rules.java tests/RulesTest.java
java -cp build/test com.messagespotlight.app.RulesTest
```
- Samsung lock-screen appearance, exact current notification channels, SMS category, tap behavior, permission workflow and real-world connection stability remain unverified.

## Research
- Android NotificationListenerService: https://developer.android.com/reference/android/service/notification/NotificationListenerService
- Android notification grouping: https://developer.android.com/develop/ui/compose/notifications
- Notification.Builder: https://developer.android.com/reference/android/app/Notification.Builder
- Android notification permissions: https://developer.android.com/develop/ui/compose/notifications/notification-permission
- Samsung notification settings: https://www.samsung.com/us/support/answer/ANS10002524/
- Discord Android notification settings: https://support.discord.com/hc/en-us/articles/218892547--Mobile-Notifications-Settings-101
- Unofficial Discord channel identifiers: https://docs.discord.foundation/topics/push-notifications
- Android restricted settings: https://support.google.com/android/answer/12623953
- Samsung sideloading and Auto Blocker: https://www.samsung.com/us/support/troubleshoot/TSG10001914/
