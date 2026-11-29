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
    private static final int MAX_ITEMS = 300;

    static final class Item {
        String id;    // 고유 id (key@postTime)
        String key;   // 원래 알림 key (같은 알림 갱신 시 덮어쓰기용)
        String pkg;
        String app;
        String title;
        String text;
        long time;
    }

    private Store() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context c) {
        return prefs(c).getBoolean(KEY_ENABLED, true);
    }

    static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_ENABLED, on).apply();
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
}
