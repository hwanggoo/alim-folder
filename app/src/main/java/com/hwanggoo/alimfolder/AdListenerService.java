package com.hwanggoo.alimfolder;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 다른 앱 알림을 듣고 rules.json 규칙으로 분류한다.
 * - 광고: 원래 알림을 지우고 "광고" 폴더로
 * - 묶어서(설정에서 켰을 때): 원래 알림을 지우고 카테고리 폴더로
 * - 그대로: 건드리지 않음 (중요 알림, 메신저 대화 등)
 *
 * 알림창 표시: 폴더 하나 = 알림 묶음(그룹) 하나.
 * 묶음을 누르면 앱이 열리지 않고 그 자리에서 펼쳐져 원래 알림들이 보이고,
 * 펼친 알림을 누르면 원래 앱 화면이 열린다.
 */
public class AdListenerService extends NotificationListenerService {

    static final String CHANNEL_ID = "ad_folder";            // 광고 폴더 (v0.1부터)
    static final String CATEGORY_CHANNEL_ID = "category_folder";
    static final String EXTRA_FOLDER = "folder";

    private static final String GROUP_PREFIX = "com.hwanggoo.alimfolder.folder.";
    private static final String TAG_SUMMARY = "summary:";
    private static final int ID_SUMMARY = 1;   // 폴더 묶음 (tag = summary:폴더)
    private static final int ID_CHILD = 2;     // 묶음 안 알림 (tag = 항목 id)
    private static final int CHILD_LIMIT = 8;  // 폴더당 알림창에 펼쳐 보일 개수
    private static final int TOTAL_LIMIT = 40; // 안드로이드는 앱당 알림 수를 제한함 (약 50개)

    // 원래 알림을 눌렀을 때 열리던 화면 (앱이 살아있는 동안만 보관)
    private static final Map<String, PendingIntent> INTENTS = new HashMap<>();
    // 원래 알림의 버튼(끄기·답장 등) — 폴더 안에서도 그대로 쓸 수 있게
    private static final Map<String, Notification.Action[]> ACTIONS = new HashMap<>();
    private static final Map<String, Bitmap> APP_ICONS = new HashMap<>();
    static volatile AdListenerService instance;

    @Override
    public void onListenerConnected() {
        instance = this;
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
    public void onListenerDisconnected() {
        instance = null;
        rebind(this);
    }

    /**
     * 앱을 업데이트하거나 시스템이 정리하면 알림 감시가 끊긴 채로 남는 경우가 있다 (특히 삼성).
     * 시스템에 다시 연결을 요청하고, 그래도 안 되면 서비스를 껐다 켜서 강제로 다시 붙인다.
     */
    static void rebind(Context c) {
        android.content.ComponentName cn = new android.content.ComponentName(c, AdListenerService.class);
        try {
            NotificationListenerService.requestRebind(cn);
        } catch (Exception ignored) {
        }
    }

    static void hardRebind(Context c) {
        android.content.ComponentName cn = new android.content.ComponentName(c, AdListenerService.class);
        PackageManager pm = c.getPackageManager();
        try {
            pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        } catch (Exception ignored) {
        }
        rebind(c);
    }

    /** 앱 폴더를 바꾼 직후, 지금 알림창에 떠 있는 그 앱 알림을 바로 다시 분류한다. */
    static void reprocess(String key) {
        int bar = key.indexOf('|');
        String pkg = bar < 0 ? key : key.substring(0, bar);
        AdListenerService s = instance;
        if (s == null) return;
        try {
            StatusBarNotification[] active = s.getActiveNotifications();
            if (active == null) return;
            for (StatusBarNotification sbn : active) {
                if (pkg.equals(sbn.getPackageName())) s.handle(sbn);
            }
        } catch (Exception ignored) {
        }
    }

    /** 지금 떠 있는 상시 알림(걸음 수·실행 중 표시 등). 다른 앱이 지울 수 없어서 목록만 보여준다. */
    static List<StatusBarNotification> ongoing(Context c) {
        List<StatusBarNotification> out = new ArrayList<>();
        AdListenerService s = instance;
        if (s == null) return out;
        try {
            StatusBarNotification[] active = s.getActiveNotifications();
            if (active == null) return out;
            Set<String> seen = new HashSet<>();
            Rules rules = Rules.get(c);
            for (StatusBarNotification sbn : active) {
                if (c.getPackageName().equals(sbn.getPackageName())) continue;
                if (sbn.isClearable() && !sbn.isOngoing()) continue;
                if (rules.keep(sbn.getPackageName(), sbn.getNotification().category)) continue;
                if ("android".equals(sbn.getPackageName()) || "com.android.systemui".equals(sbn.getPackageName())) continue;
                String k = sbn.getPackageName() + "|" + sbn.getNotification().getChannelId();
                if (seen.add(k)) out.add(sbn);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            handle(sbn);
        } catch (Exception ignored) {
        }
    }

    /** 내가 띄운 묶음 알림을 사용자가 누르거나 지우면 폴더에서도 뺀다. */
    @Override
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap, int reason) {
        try {
            if (!getPackageName().equals(sbn.getPackageName())) return;
            String tag = sbn.getTag();
            if (tag == null) return;
            boolean byUser = reason == REASON_CLICK || reason == REASON_CANCEL
                    || reason == REASON_CANCEL_ALL || reason == REASON_GROUP_SUMMARY_CANCELED;
            if (!byUser) return;
            if (tag.startsWith(TAG_SUMMARY)) {
                for (String id : Store.clearFolder(this, tag.substring(TAG_SUMMARY.length()))) forget(id);
            } else {
                Store.remove(this, tag);
                forget(tag);
            }
            refreshFolder(this);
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
        String head = app + " (" + pkg + ")\n" + (title.isEmpty() ? text : title);
        String folder, category;
        boolean ad;

        // 카카오톡은 보낸 사람(채널)별로 기록·지정 ("com.kakao.talk|메가쇼")
        boolean kakao = "com.kakao.talk".equals(pkg) && !title.isEmpty();
        String seenKey = kakao ? pkg + "|" + title : pkg;
        String seenLabel = kakao ? "카톡 · " + title : app;
        String forced = kakao ? Store.appFolder(this, seenKey) : null;   // 내가 직접 정한 폴더가 최우선
        if (forced == null) forced = Store.appFolder(this, pkg);
        if (Store.KEEP_AS_IS.equals(forced)) {
            Store.log(this, head + "\n→ 그대로  [내가 지정]");
            Store.noteApp(this, seenKey, seenLabel, "그대로 두기 (직접 지정)");
            return;
        } else if (forced != null) {
            folder = forced;
            category = forced;
            ad = Rules.AD_FOLDER.equals(forced);
            Store.log(this, head + "\n→ " + forced + "  [내가 지정]");
            Store.noteApp(this, seenKey, seenLabel, forced + " 폴더 (직접 지정)");
        } else {
            if (Rules.get(this).keep(pkg, n.category, all)) {
                Store.log(this, head + "\n→ 그대로  [알람·통화·다운로드 등 버튼이 중요한 알림]");
                Store.noteApp(this, seenKey, seenLabel, "그대로 (버튼이 중요한 알림)");
                return;
            }
            Rules.Result r = Rules.get(this).classify(pkg, app, appKind(this, pkg), title, all, n.category, messaging, Store.keywords(this));
            Store.log(this, head + "\n→ " + r.folder + (r.ad ? " · 광고" : "") + " · " + r.action + "  [" + r.reason + "]");
            if (Rules.KEEP.equals(r.action)) {
                Store.noteApp(this, seenKey, seenLabel, "그대로 (" + r.reason + ")");
                return;
            }
            if (Rules.BUNDLE.equals(r.action) && !Store.isCategoryEnabled(this)) {
                Store.noteApp(this, seenKey, seenLabel, "그대로 (카테고리 묶기 꺼짐)");
                return;
            }
            folder = r.targetFolder();
            category = r.folder;
            ad = r.ad;
            Store.noteApp(this, seenKey, seenLabel, folder + " 폴더 (자동)");
        }

        Store.Item item = new Store.Item();
        item.key = sbn.getKey();
        item.id = sbn.getKey() + "@" + sbn.getPostTime();
        item.pkg = pkg;
        item.app = app;
        item.title = title;
        item.text = big.isEmpty() ? text : big;
        item.time = sbn.getPostTime();
        item.folder = folder;
        item.category = category;
        item.ad = ad;

        String replaced = Store.add(this, item);
        synchronized (INTENTS) {
            if (replaced != null) { INTENTS.remove(replaced); ACTIONS.remove(replaced); }
            if (n.contentIntent != null) INTENTS.put(item.id, n.contentIntent);
            if (n.actions != null && n.actions.length > 0) ACTIONS.put(item.id, n.actions);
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
        ad.setDescription("모아둔 광고 알림을 묶어서 보여줍니다");
        ad.setShowBadge(false);
        nm.createNotificationChannel(ad);

        NotificationChannel cat = new NotificationChannel(
                CATEGORY_CHANNEL_ID, "카테고리 폴더", NotificationManager.IMPORTANCE_LOW);
        cat.setDescription("금융·쇼핑 등 카테고리별로 묶은 알림을 보여줍니다");
        cat.setShowBadge(false);
        nm.createNotificationChannel(cat);
    }

    /** 폴더 묶음과 그 안의 알림들을 다시 그린다. */
    static synchronized void refreshFolder(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        ensureChannel(c);

        Rules rules = Rules.get(c);
        Map<String, List<Store.Item>> byFolder = new LinkedHashMap<>();
        for (String name : rules.sortedFolders(c)) byFolder.put(name, new ArrayList<>());
        for (Store.Item it : Store.load(c)) {
            List<Store.Item> list = byFolder.get(it.folder);
            if (list == null) list = byFolder.get(Rules.OTHER);
            if (list != null) list.add(it);
        }

        Set<String> keep = new HashSet<>();
        int budget = TOTAL_LIMIT;
        int order = 0;
        try {
            for (Map.Entry<String, List<Store.Item>> e : byFolder.entrySet()) {
                List<Store.Item> items = e.getValue();
                if (items.isEmpty() || budget < 2) continue;
                String folder = e.getKey();
                // 폴더 하나 = 알림 카드 하나. (삼성 알림창은 앱 안의 묶음을 풀어서 보여주기 때문에
                //  알림을 하나씩 따로 올리면 같은 폴더가 여러 카드로 흩어짐 → 카드 안에 목록으로 넣는다)
                nm.notify(TAG_SUMMARY + folder, ID_SUMMARY, folderCard(c, folder, items, order));
                keep.add(TAG_SUMMARY + folder + "|" + ID_SUMMARY);
                budget -= 1;
                order++;
            }
            // 더 이상 필요 없는 알림(지워진 항목, 예전 버전 알림) 정리
            for (StatusBarNotification s : nm.getActiveNotifications()) {
                if (!keep.contains(s.getTag() + "|" + s.getId())) nm.cancel(s.getTag(), s.getId());
            }
        } catch (SecurityException ignored) {
            // 알림 권한 없음
        }
    }

    private static String channelFor(String folder) {
        return Rules.AD_FOLDER.equals(folder) ? CHANNEL_ID : CATEGORY_CHANNEL_ID;
    }

    private static final int CARD_LINES = 6;   // 카드를 펼쳤을 때 보이는 줄 수

    /**
     * 폴더 카드: 제목 = 🟠 금융 폴더 · 3개, 펼치면 최근 알림 목록(앱 이름 굵게).
     * 버튼: 최근 알림 열기(원래 앱) · 전체 보기(이 앱의 폴더 화면) · 모두 지우기.
     * 카드 본문에는 열기 동작을 두지 않아 눌러도 앱으로 넘어가지 않고 펼쳐 보기만 한다.
     */
    private static Notification folderCard(Context c, String folder, List<Store.Item> items, int order) {
        Rules rules = Rules.get(c);
        Store.Item latest = items.get(0);
        Notification.InboxStyle style = new Notification.InboxStyle()
                .setBigContentTitle(rules.emoji(c, folder) + " " + folder + " 폴더 · " + items.size() + "개");
        for (int i = 0; i < Math.min(CARD_LINES, items.size()); i++) style.addLine(boldLine(items.get(i)));
        if (items.size() > CARD_LINES) style.setSummaryText("+" + (items.size() - CARD_LINES) + "개 더 · 전체 보기에서 확인");

        Notification.Builder b = new Notification.Builder(c, channelFor(folder))
                .setSmallIcon(Rules.icon(folder))
                .setColor(rules.color(c, folder))
                .setContentTitle(rules.emoji(c, folder) + " " + folder + " 폴더 · " + items.size() + "개")
                .setContentText(boldLine(latest))
                .setLargeIcon(folderTile(c, folder, latest.pkg))
                .setStyle(style)
                .setNumber(items.size())
                .setSortKey(String.format(Locale.ROOT, "%02d", order))
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setWhen(latest.time)
                .addAction(new Notification.Action.Builder(null, latest.app + " 열기", childIntent(c, latest)).build())
                .addAction(new Notification.Action.Builder(null, "전체 보기", openIntent(c, folder)).build())
                .addAction(new Notification.Action.Builder(null, "모두 지우기", ClearReceiver.intent(c, folder)).build());
        return b.build();
    }

    /** 목록 한 줄: **앱 이름**  제목 · 내용 */
    private static CharSequence boldLine(Store.Item it) {
        String body = it.title.isEmpty() ? it.text : (it.text.isEmpty() ? it.title : it.title + " · " + it.text);
        android.text.SpannableString sp = new android.text.SpannableString(it.app + "  " + body.replace('\n', ' '));
        sp.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, it.app.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sp;
    }

    /** 묶음 안에 펼쳐지는 원래 알림. 누르면 원래 앱 화면이 열린다. */
    private static Notification child(Context c, String folder, Store.Item it) {
        Rules rules = Rules.get(c);
        // 제목 = 폴더 이름 (분류가 먼저 보이게), 내용 = 앱 이름 · 알림 내용
        String msg = it.title.isEmpty() ? it.text : (it.text.isEmpty() ? it.title : it.title + " · " + it.text);
        String body = it.app + " · " + msg;
        String big = it.app + " · " + (it.title.isEmpty() ? it.text : (it.text.isEmpty() ? it.title : it.title + "\n" + it.text));
        Notification.Builder b = new Notification.Builder(c, channelFor(folder))
                .setSmallIcon(Rules.icon(folder))
                .setColor(rules.color(c, folder))
                // 삼성 알림창은 묶음 제목 대신 첫 알림을 보여주므로, 폴더 이름을 제목 맨 앞에 둔다
                .setContentTitle(rules.emoji(c, folder) + " " + folder + " 폴더")
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(big))
                .setGroup(GROUP_PREFIX + folder)
                .setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
                .setSortKey(String.format(Locale.ROOT, "%019d", Long.MAX_VALUE - it.time))
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setShowWhen(true)
                .setWhen(it.time)
                .setContentIntent(childIntent(c, it));
        Notification.Action[] acts;
        synchronized (INTENTS) {
            acts = ACTIONS.get(it.id);
        }
        if (acts != null) {
            for (int i = 0; i < Math.min(3, acts.length); i++) {
                if (acts[i] != null) b.addAction(acts[i]);
            }
        }
        // 오른쪽 그림: 폴더 색 타일 + 원래 앱 아이콘 배지
        b.setLargeIcon(folderTile(c, folder, it.pkg));
        return b.build();
    }

    private static PendingIntent childIntent(Context c, Store.Item it) {
        synchronized (INTENTS) {
            PendingIntent original = INTENTS.get(it.id);
            if (original != null) return original;
        }
        Intent launch = c.getPackageManager().getLaunchIntentForPackage(it.pkg);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return PendingIntent.getActivity(c, it.id.hashCode(), launch,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        }
        return openIntent(c, it.folder);
    }

    private static PendingIntent openIntent(Context c, String folder) {
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (folder != null) open.putExtra(EXTRA_FOLDER, folder);
        return PendingIntent.getActivity(c, ("open:" + folder).hashCode(), open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static String line(Store.Item it) {
        String body = it.title.isEmpty() ? it.text : it.title;
        return it.app + " · " + body;
    }

    private static final Map<String, Bitmap> TILES = new HashMap<>();

    /**
     * 알림창 오른쪽에 들어가는 폴더 그림. 삼성 알림창은 왼쪽에 항상 앱 아이콘을 그려서
     * 폴더마다 다른 아이콘·색은 이 그림(큰 아이콘)으로 보여준다.
     * 옅은 폴더색 타일 + 진한 선 아이콘, pkg가 있으면 오른쪽 아래에 원래 앱 아이콘 배지.
     */
    static Bitmap folderTile(Context c, String folder, String pkg) {
        Rules rules = Rules.get(c);
        int deep = rules.colorLight(c, folder);
        String key = "v2|" + folder + "|" + deep + "|" + pkg;
        synchronized (TILES) {
            if (TILES.containsKey(key)) return TILES.get(key);
        }
        int s = Math.round(64 * c.getResources().getDisplayMetrics().density);
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        // 앱 아이콘과 같은 스타일: 폴더 색 그라데이션(밝은 톤 → 진한 톤) + 흰 아이콘
        int lr = Math.round(android.graphics.Color.red(deep) + (255 - android.graphics.Color.red(deep)) * 0.28f);
        int lg = Math.round(android.graphics.Color.green(deep) + (255 - android.graphics.Color.green(deep)) * 0.28f);
        int lb = Math.round(android.graphics.Color.blue(deep) + (255 - android.graphics.Color.blue(deep)) * 0.28f);
        p.setShader(new android.graphics.LinearGradient(0, 0, s, s,
                android.graphics.Color.rgb(lr, lg, lb), deep, android.graphics.Shader.TileMode.CLAMP));
        cv.drawRoundRect(0, 0, s, s, s * 0.3f, s * 0.3f, p);
        p.setShader(null);
        boolean badge = pkg != null;
        try {
            Drawable icon = c.getDrawable(Rules.icon(folder)).mutate();
            icon.setTint(android.graphics.Color.WHITE);
            int in = Math.round(s * (badge ? 0.16f : 0.2f));
            int shift = badge ? Math.round(s * 0.06f) : 0;
            icon.setBounds(in - shift, in - shift, s - in - shift, s - in - shift);
            icon.draw(cv);
        } catch (Exception ignored) {
        }
        if (badge) {
            Bitmap app = appIcon(c, pkg);
            if (app != null) {
                float d = s * 0.46f, x = s - d, y = s - d;
                p.setColor(android.graphics.Color.WHITE);
                cv.drawCircle(x + d / 2, y + d / 2, d / 2, p);
                float pad = s * 0.03f;
                android.graphics.RectF dst = new android.graphics.RectF(x + pad, y + pad, x + d - pad, y + d - pad);
                android.graphics.Path clip = new android.graphics.Path();
                clip.addOval(dst, android.graphics.Path.Direction.CW);
                cv.save();
                cv.clipPath(clip);
                cv.drawBitmap(app, null, dst, new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
                cv.restore();
            }
        }
        synchronized (TILES) {
            TILES.put(key, bmp);
        }
        return bmp;
    }

    private static Bitmap appIcon(Context c, String pkg) {
        synchronized (APP_ICONS) {
            if (APP_ICONS.containsKey(pkg)) return APP_ICONS.get(pkg);
        }
        Bitmap bmp = null;
        try {
            Drawable d = c.getPackageManager().getApplicationIcon(pkg);
            if (d instanceof BitmapDrawable) {
                bmp = ((BitmapDrawable) d).getBitmap();
            } else {
                int size = Math.round(48 * c.getResources().getDisplayMetrics().density);
                bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                d.setBounds(0, 0, size, size);
                d.draw(canvas);
            }
        } catch (Exception ignored) {
        }
        synchronized (APP_ICONS) {
            APP_ICONS.put(pkg, bmp);
        }
        return bmp;
    }

    // ---------- 앱 목록에서 항목 열기 ----------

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
            if (id == null) { INTENTS.clear(); ACTIONS.clear(); }
            else { INTENTS.remove(id); ACTIONS.remove(id); }
        }
    }

    // ---------- 유틸 ----------

    private static String str(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }

    /** 설치 정보에 적힌 앱 종류 (지도·게임·뉴스 등). 없으면 null */
    static String appKind(Context c, String pkg) {
        try {
            int k = c.getPackageManager().getApplicationInfo(pkg, 0).category;
            switch (k) {
                case android.content.pm.ApplicationInfo.CATEGORY_MAPS: return "maps";
                case android.content.pm.ApplicationInfo.CATEGORY_GAME: return "game";
                case android.content.pm.ApplicationInfo.CATEGORY_NEWS: return "news";
                case android.content.pm.ApplicationInfo.CATEGORY_SOCIAL: return "social";
                case android.content.pm.ApplicationInfo.CATEGORY_AUDIO: return "audio";
                case android.content.pm.ApplicationInfo.CATEGORY_VIDEO: return "video";
                case android.content.pm.ApplicationInfo.CATEGORY_IMAGE: return "image";
                default: return null;
            }
        } catch (Exception e) {
            return null;
        }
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
