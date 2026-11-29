package com.hwanggoo.alimfolder;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 다른 앱 알림을 듣고 rules.json 규칙으로 분류한다.
 * - 광고: 원래 알림을 지우고 "광고" 폴더에 조용히 보관
 * - 묶어서(설정에서 켰을 때): 원래 알림을 지우고 카테고리 폴더 알림으로 묶음
 * - 그대로: 건드리지 않음 (중요 알림, 메신저 대화 등)
 * 폴더 알림들은 하나의 그룹("알림 폴더")으로 묶여 알림창에 표시된다.
 */
public class AdListenerService extends NotificationListenerService {

    static final String CHANNEL_ID = "ad_folder";            // 광고 폴더 (v0.1부터)
    static final String CATEGORY_CHANNEL_ID = "category_folder";
    static final String GROUP_KEY = "com.hwanggoo.alimfolder.FOLDERS";
    static final String EXTRA_FOLDER = "folder";
    static final int FOLDER_NOTIFICATION_ID = 1001;           // 광고 폴더 알림 id
    static final int SUMMARY_NOTIFICATION_ID = 1000;
    private static final int CATEGORY_ID_BASE = 2000;
    private static final int PREVIEW_LINES = 6;

    // 원래 알림을 눌렀을 때 열리던 화면 (앱이 살아있는 동안만 보관)
    private static final Map<String, PendingIntent> INTENTS = new HashMap<>();

    @Override
    public void onListenerConnected() {
        ensureChannel(this);
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active != null) {
                for (StatusBarNotification sbn : active) handle(sbn);
            }
        } catch (Exception ignored) {
        }
        refreshFolder(this);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            handle(sbn);
        } catch (Exception ignored) {
        }
    }

    private void handle(StatusBarNotification sbn) {
        if (!Store.isEnabled(this)) return;
        if (getPackageName().equals(sbn.getPackageName())) return;
        if (!sbn.isClearable() || sbn.isOngoing()) return; // 걸음 수 같은 상시 알림은 못 지움

        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        Bundle ex = n.extras;
        String title = str(ex.getCharSequence(Notification.EXTRA_TITLE));
        String text = str(ex.getCharSequence(Notification.EXTRA_TEXT));
        String big = str(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
        String sub = str(ex.getCharSequence(Notification.EXTRA_SUB_TEXT));
        String ticker = str(n.tickerText);
        String all = title + " " + text + " " + big + " " + sub + " " + ticker;

        String template = ex.getString(Notification.EXTRA_TEMPLATE, "");
        boolean messaging = Notification.CATEGORY_MESSAGE.equals(n.category)
                || template.endsWith("MessagingStyle")
                || ex.containsKey(Notification.EXTRA_MESSAGES);

        String pkg = sbn.getPackageName();
        String app = appLabel(this, pkg);
        Rules.Result r = Rules.get(this).classify(pkg, title, all, n.category, messaging, Store.keywords(this));

        Store.log(this, app + " (" + pkg + ")\n" + (title.isEmpty() ? text : title)
                + "\n→ " + r.folder + (r.ad ? " · 광고" : "") + " · " + r.action + "  [" + r.reason + "]");

        if (Rules.KEEP.equals(r.action)) return;
        if (Rules.BUNDLE.equals(r.action) && !Store.isCategoryEnabled(this)) return;

        Store.Item item = new Store.Item();
        item.key = sbn.getKey();
        item.id = sbn.getKey() + "@" + sbn.getPostTime();
        item.pkg = pkg;
        item.app = app;
        item.title = title;
        item.text = big.isEmpty() ? text : big;
        item.time = sbn.getPostTime();
        item.folder = r.targetFolder();
        item.category = r.folder;
        item.ad = r.ad;

        String replaced = Store.add(this, item);
        synchronized (INTENTS) {
            if (replaced != null) INTENTS.remove(replaced);
            if (n.contentIntent != null) INTENTS.put(item.id, n.contentIntent);
        }

        cancelNotification(sbn.getKey());
        refreshFolder(this);
    }

    // ---------- 폴더 알림 ----------

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel ad = new NotificationChannel(
                CHANNEL_ID, "광고 폴더", NotificationManager.IMPORTANCE_LOW);
        ad.setDescription("모아둔 광고 알림을 하나로 보여줍니다");
        ad.setShowBadge(false);
        nm.createNotificationChannel(ad);

        NotificationChannel cat = new NotificationChannel(
                CATEGORY_CHANNEL_ID, "카테고리 폴더", NotificationManager.IMPORTANCE_LOW);
        cat.setDescription("금융·쇼핑 등 카테고리별로 묶은 알림을 보여줍니다");
        cat.setShowBadge(false);
        nm.createNotificationChannel(cat);
    }

    static int notificationId(Context c, String folder) {
        if (Rules.AD_FOLDER.equals(folder)) return FOLDER_NOTIFICATION_ID;
        int idx = Rules.get(c).folderNames().indexOf(folder);
        return CATEGORY_ID_BASE + Math.max(idx, 0);
    }

    /** 폴더별 알림과 묶음 요약 알림을 다시 그린다. */
    static void refreshFolder(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        ensureChannel(c);

        Rules rules = Rules.get(c);
        List<String> names = rules.sortedFolders(c); // 중요도 높은 폴더부터
        Map<String, List<Store.Item>> byFolder = new LinkedHashMap<>();
        for (String name : names) byFolder.put(name, new ArrayList<>());
        for (Store.Item it : Store.load(c)) {
            List<Store.Item> list = byFolder.get(it.folder);
            if (list == null) list = byFolder.get(Rules.OTHER);
            if (list != null) list.add(it);
        }

        List<String> summaryLines = new ArrayList<>();
        int total = 0;
        long latest = 0;
        try {
            for (Map.Entry<String, List<Store.Item>> e : byFolder.entrySet()) {
                String folder = e.getKey();
                List<Store.Item> items = e.getValue();
                int id = notificationId(c, folder);
                if (items.isEmpty()) {
                    nm.cancel(id);
                    continue;
                }
                total += items.size();
                latest = Math.max(latest, items.get(0).time);
                int order = summaryLines.size();
                summaryLines.add(rules.emoji(c, folder) + " " + folder + " " + items.size() + "개 · " + line(items.get(0)));
                nm.notify(id, folderNotification(c, folder, items, id, order));
            }
            if (total == 0) {
                nm.cancel(SUMMARY_NOTIFICATION_ID);
                return;
            }
            Notification.InboxStyle style = new Notification.InboxStyle();
            for (String l : summaryLines) style.addLine(l);
            Notification summary = new Notification.Builder(c, CATEGORY_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_folder)
                    .setContentTitle("알림 폴더 · " + total + "개")
                    .setContentText(summaryLines.get(0))
                    .setStyle(style)
                    .setContentIntent(openIntent(c, null, SUMMARY_NOTIFICATION_ID))
                    .setColor(rules.color(c, firstFolder(byFolder)))
                    .setGroup(GROUP_KEY)
                    .setGroupSummary(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(true)
                    .setWhen(latest)
                    .build();
            nm.notify(SUMMARY_NOTIFICATION_ID, summary);
        } catch (SecurityException ignored) {
            // 알림 권한 없음
        }
    }

    private static String firstFolder(Map<String, List<Store.Item>> byFolder) {
        for (Map.Entry<String, List<Store.Item>> e : byFolder.entrySet()) {
            if (!e.getValue().isEmpty()) return e.getKey();
        }
        return Rules.OTHER;
    }

    private static Notification folderNotification(Context c, String folder,
                                                   List<Store.Item> items, int id, int order) {
        Rules rules = Rules.get(c);
        Notification.InboxStyle style = new Notification.InboxStyle();
        int shown = Math.min(PREVIEW_LINES, items.size());
        for (int i = 0; i < shown; i++) style.addLine(line(items.get(i)));
        if (items.size() > shown) style.setSummaryText("+" + (items.size() - shown) + "개 더");

        String channel = Rules.AD_FOLDER.equals(folder) ? CHANNEL_ID : CATEGORY_CHANNEL_ID;
        return new Notification.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_folder)
                .setContentTitle(rules.emoji(c, folder) + " " + folder + " 폴더 · " + items.size() + "개")
                .setSubText(rules.importance(c, folder) + (Rules.AD_FOLDER.equals(folder) ? "" : " 중요도"))
                .setColor(rules.color(c, folder))
                .setSortKey(String.format(java.util.Locale.ROOT, "%02d", order))
                .setContentText(line(items.get(0)))
                .setStyle(style)
                .setContentIntent(openIntent(c, folder, id))
                .setGroup(GROUP_KEY)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setWhen(items.get(0).time)
                .setNumber(items.size())
                .build();
    }

    private static PendingIntent openIntent(Context c, String folder, int requestCode) {
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (folder != null) open.putExtra(EXTRA_FOLDER, folder);
        return PendingIntent.getActivity(c, requestCode, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static String line(Store.Item it) {
        String body = it.title.isEmpty() ? it.text : it.title;
        return it.app + " · " + body;
    }

    // ---------- 목록에서 항목 열기 ----------

    static void openItem(Context c, Store.Item it) {
        PendingIntent pi;
        synchronized (INTENTS) {
            pi = INTENTS.remove(it.id);
        }
        boolean opened = false;
        if (pi != null) {
            try {
                Bundle opts = null;
                if (Build.VERSION.SDK_INT >= 34) {
                    ActivityOptions ao = ActivityOptions.makeBasic();
                    ao.setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                    opts = ao.toBundle();
                }
                pi.send(c, 0, null, null, null, null, opts);
                opened = true;
            } catch (Exception ignored) {
            }
        }
        if (!opened) {
            Intent launch = c.getPackageManager().getLaunchIntentForPackage(it.pkg);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    c.startActivity(launch);
                } catch (Exception ignored) {
                }
            }
        }
        Store.remove(c, it.id);
        refreshFolder(c);
    }

    static void forget(String id) {
        synchronized (INTENTS) {
            if (id == null) INTENTS.clear();
            else INTENTS.remove(id);
        }
    }

    // ---------- 유틸 ----------

    private static String str(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }

    static String appLabel(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }
}
