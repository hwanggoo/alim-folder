package com.hwanggoo.alimfolder;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 폴더에 모인 알림과 설정을 SharedPreferences에 저장. */
final class Store {

    static final String PREFS = "alim_folder";
    static final String KEY_ITEMS = "items";
    static final String KEY_ENABLED = "enabled";
    static final String KEY_KEYWORDS = "keywords";
    static final String KEY_CATEGORIES = "categories";
    static final String KEY_LOG = "log";
    private static final int MAX_ITEMS = 500;
    private static final int MAX_LOG = 60;

    static final class Item {
        String id;    // 고유 id (key@postTime)
        String key;   // 원래 알림 key (같은 알림 갱신 시 덮어쓰기용)
        String pkg;
        String app;
        String title;
        String text;
        long time;
        String folder = Rules.AD_FOLDER; // 보관된 폴더 (광고 또는 카테고리)
        String category = "";            // 원래 카테고리 (광고여도 금융·쇼핑 등 기록)
        boolean ad;
    }

    /** 앱별 폴더 지정: 폴더에 넣지 않고 그대로 두기 */
    static final String KEEP_AS_IS = "__keep__";
    private static final int MAX_SEEN = 80;

    private Store() {}

    /** 사용자가 직접 정한 앱의 폴더 (없으면 null = 자동 분류) */
    static String appFolder(Context c, String pkg) {
        return prefs(c).getString("app_" + pkg, null);
    }

    static void setAppFolder(Context c, String pkg, String folder) {
        SharedPreferences.Editor e = prefs(c).edit();
        if (folder == null) e.remove("app_" + pkg); else e.putString("app_" + pkg, folder);
        e.apply();
    }

    /** 최근 알림을 보낸 앱 기록 (앱별 폴더 지정 목록용): pkg → [이름, 처리 결과, 시간] */
    static synchronized void noteApp(Context c, String pkg, String label, String result) {
        try {
            JSONObject all = new JSONObject(prefs(c).getString("seen", "{}"));
            JSONObject o = new JSONObject();
            o.put("label", label);
            o.put("result", result);
            o.put("time", System.currentTimeMillis());
            all.put(pkg, o);
            if (all.length() > MAX_SEEN) {
                String oldest = null; long t = Long.MAX_VALUE;
                for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
                    String k = it.next();
                    long tk = all.getJSONObject(k).optLong("time");
                    if (tk < t) { t = tk; oldest = k; }
                }
                if (oldest != null) all.remove(oldest);
            }
            prefs(c).edit().putString("seen", all.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    /** 최근 앱 목록, 최신순: {pkg, 이름, 처리 결과} */
    static List<String[]> seenApps(Context c) {
        List<String[]> out = new ArrayList<>();
        List<Long> times = new ArrayList<>();
        try {
            JSONObject all = new JSONObject(prefs(c).getString("seen", "{}"));
            for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
                String k = it.next();
                JSONObject o = all.getJSONObject(k);
                long t = o.optLong("time");
                int i = 0;
                while (i < times.size() && times.get(i) > t) i++;
                times.add(i, t);
                out.add(i, new String[]{k, o.optString("label", k), o.optString("result", "")});
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context c) {
        return prefs(c).getBoolean(KEY_ENABLED, true);
    }

    static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_ENABLED, on).apply();
    }

    /** 광고가 아닌 알림도 카테고리 폴더로 묶을지 (기본 켜짐) */
    static boolean isCategoryEnabled(Context c) {
        return prefs(c).getBoolean(KEY_CATEGORIES, true);
    }

    static void setCategoryEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_CATEGORIES, on).apply();
    }

    /** 사용자가 바꾼 폴더 중요도 (없으면 빈 문자열) */
    static String importance(Context c, String folder) {
        return prefs(c).getString("imp_" + folder, "");
    }

    static void setImportance(Context c, String folder, String level) {
        prefs(c).edit().putString("imp_" + folder, level).apply();
    }

    static String keywordsRaw(Context c) {
        return prefs(c).getString(KEY_KEYWORDS, "");
    }

    static void setKeywords(Context c, String raw) {
        prefs(c).edit().putString(KEY_KEYWORDS, raw).apply();
    }

    static List<String> keywords(Context c) {
        List<String> out = new ArrayList<>();
        for (String s : keywordsRaw(c).split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    static synchronized List<Item> load(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY_ITEMS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Item it = new Item();
                it.id = o.optString("id");
                it.key = o.optString("key");
                it.pkg = o.optString("pkg");
                it.app = o.optString("app");
                it.title = o.optString("title");
                it.text = o.optString("text");
                it.time = o.optLong("time");
                it.folder = o.optString("folder", Rules.AD_FOLDER);
                it.category = o.optString("category", "");
                it.ad = o.optBoolean("ad", Rules.AD_FOLDER.equals(it.folder));
                out.add(it);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void save(Context c, List<Item> items) {
        JSONArray arr = new JSONArray();
        try {
            for (Item it : items) {
                JSONObject o = new JSONObject();
                o.put("id", it.id);
                o.put("key", it.key);
                o.put("pkg", it.pkg);
                o.put("app", it.app);
                o.put("title", it.title);
                o.put("text", it.text);
                o.put("time", it.time);
                o.put("folder", it.folder);
                o.put("category", it.category);
                o.put("ad", it.ad);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        prefs(c).edit().putString(KEY_ITEMS, arr.toString()).apply();
    }

    /** 최신순으로 맨 앞에 추가. 같은 key가 있으면 교체. 교체된 이전 id를 반환(없으면 null). */
    static synchronized String add(Context c, Item item) {
        List<Item> items = load(c);
        String replacedId = null;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).key.equals(item.key)) {
                replacedId = items.get(i).id;
                items.remove(i);
                break;
            }
        }
        items.add(0, item);
        while (items.size() > MAX_ITEMS) items.remove(items.size() - 1);
        save(c, items);
        return replacedId;
    }

    /** 이미 모인 한 앱의 알림을 다른 폴더로 옮김 (앱별 폴더 지정 직후) */
    static synchronized void moveApp(Context c, String key, String folder) {
        int bar = key.indexOf('|');
        String pkg = bar < 0 ? key : key.substring(0, bar);
        String sender = bar < 0 ? null : key.substring(bar + 1);
        List<Item> items = load(c);
        for (Item it : items) {
            if (pkg.equals(it.pkg) && (sender == null || sender.equals(it.title))) {
                it.folder = folder;
                it.category = folder;
                it.ad = Rules.AD_FOLDER.equals(folder);
            }
        }
        save(c, items);
    }

    static synchronized void remove(Context c, String id) {
        List<Item> items = load(c);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(id)) {
                items.remove(i);
                break;
            }
        }
        save(c, items);
    }

    static synchronized void clear(Context c) {
        save(c, new ArrayList<>());
    }

    /** 한 폴더만 비우기. 지워진 항목 id 목록을 돌려준다. */
    static synchronized List<String> clearFolder(Context c, String folder) {
        List<Item> items = load(c);
        List<Item> keep = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        for (Item it : items) {
            if (it.folder.equals(folder)) removed.add(it.id); else keep.add(it);
        }
        save(c, keep);
        return removed;
    }

    // ---------- 분류 기록 (최근 알림이 어떻게 분류됐는지) ----------

    static synchronized void log(Context c, String line) {
        try {
            JSONArray old = new JSONArray(prefs(c).getString(KEY_LOG, "[]"));
            JSONArray arr = new JSONArray();
            arr.put(line);
            for (int i = 0; i < old.length() && arr.length() < MAX_LOG; i++) arr.put(old.getString(i));
            prefs(c).edit().putString(KEY_LOG, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    static synchronized List<String> loadLog(Context c) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY_LOG, "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(arr.getString(i));
        } catch (Exception ignored) {
        }
        return out;
    }
}
