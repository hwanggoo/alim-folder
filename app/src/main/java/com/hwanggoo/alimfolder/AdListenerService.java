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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 다른 앱 알림을 듣고, "(광고)" 알림이면 원래 알림을 지우고
 * "광고 폴더" 알림 하나로 모아 보여준다.
 */
public class AdListenerService extends NotificationListenerService {

    static final String CHANNEL_ID = "ad_folder";
    static final int FOLDER_NOTIFICATION_ID = 1001;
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

        if (Classifier.isProtected(all)) return;
        if (!Classifier.isAd(all, Store.keywords(this))) return;

        Store.Item item = new Store.Item();
        item.key = sbn.getKey();
        item.id = sbn.getKey() + "@" + sbn.getPostTime();
        item.pkg = sbn.getPackageName();
        item.app = appLabel(this, item.pkg);
        item.title = title;
        item.text = big.isEmpty() ? text : big;
        item.time = sbn.getPostTime();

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
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "광고 폴더", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("모아둔 광고 알림을 하나로 보여줍니다");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    static void refreshFolder(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        List<Store.Item> items = Store.load(c);
        if (items.isEmpty()) {
            nm.cancel(FOLDER_NOTIFICATION_ID);
            return;
        }
        ensureChannel(c);

        Notification.InboxStyle style = new Notification.InboxStyle();
        int shown = Math.min(PREVIEW_LINES, items.size());
        for (int i = 0; i < shown; i++) {
            style.addLine(line(items.get(i)));
        }
        if (items.size() > shown) {
            style.setSummaryText("+" + (items.size() - shown) + "개 더");
        }

        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification folder = new Notification.Builder(c, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_folder)
                .setContentTitle("광고 폴더 · " + items.size() + "개")
                .setContentText(line(items.get(0)))
                .setStyle(style)
                .setContentIntent(pi)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setWhen(items.get(0).time)
                .setNumber(items.size())
                .build();
        try {
            nm.notify(FOLDER_NOTIFICATION_ID, folder);
        } catch (SecurityException ignored) {
            // 알림 권한 없음
        }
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
