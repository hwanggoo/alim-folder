package com.hwanggoo.alimfolder;

import android.content.Context;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * assets/rules.json 을 읽어서 알림 하나를 폴더(카테고리)로 분류한다.
 *
 * 순서
 * 1. 중요 키워드(인증번호·보안 등) → "중요", 그대로
 * 2. 메신저 개인 대화 → 그대로 (카카오톡은 채널·알림톡이면 분류 계속)
 * 3. 광고 판별 → 광고면 "광고" 폴더에 조용히 보관
 * 4. 폴더: 앱 분류표 → 내용 키워드 → 안드로이드 알림 카테고리 → "기타"
 */
final class Rules {

    static final String AD_FOLDER = "광고";
    static final String IMPORTANT = "중요";
    static final String MESSENGER = "메신저·메일";
    static final String OTHER = "기타";

    static final String KEEP = "그대로";
    static final String BUNDLE = "묶어서";
    static final String HIDE = "조용히 보관";

    private static final String KAKAO_TALK = "com.kakao.talk";

    static final class Result {
        String folder;   // 카테고리 폴더 (금융, 부동산 ...)
        boolean ad;      // 광고 여부
        String action;   // 그대로 / 묶어서 / 조용히 보관
        String reason;   // 왜 이렇게 분류됐는지 (기록 화면용)

        String targetFolder() { return ad ? AD_FOLDER : folder; }
    }

    private static Rules instance;

    private final Map<String, String> apps = new HashMap<>();
    private final List<String> important = new ArrayList<>();
    private final List<String> adMarkers = new ArrayList<>();
    private final Set<String> adAndroidCats = new HashSet<>();
    private final Map<String, Integer> adKeywords = new LinkedHashMap<>();
    private int adThreshold = 2;
    private final LinkedHashMap<String, List<String>> folderKeywords = new LinkedHashMap<>();
    private final Map<String, String> folderActions = new HashMap<>();
    private final Map<String, String> androidFallback = new HashMap<>();
    private final LinkedHashMap<String, List<String>> kakaoHint = new LinkedHashMap<>();

    // 중요도: 높음 / 보통 / 낮음 / 광고
    static final String[] LEVELS = {"높음", "보통", "낮음", "광고"};
    private final Map<String, String> folderImportance = new HashMap<>();
    private final Map<String, Integer> levelColor = new HashMap<>();   // 진한 선·글자 색
    private final Map<String, Integer> levelColorDark = new HashMap<>(); // 다크 모드용 밝은 선 색
    private float tintLight = 0.12f, tintDark = 0.18f;                  // 배경 = 선 색 + 투명도
    private final java.util.Set<String> keepCategories = new java.util.HashSet<>();
    private final java.util.Set<String> keepApps = new java.util.HashSet<>();
    private final List<String> keepKeywords = new ArrayList<>();
    private final LinkedHashMap<String, List<String>> appNameKeywords = new LinkedHashMap<>();
    private final Map<String, String> appCategoryFallback = new HashMap<>();
    private final Map<String, String> levelEmoji = new HashMap<>();

    // 카테고리 아이콘 (흰색 실루엣, 알림 아이콘·버튼에 색을 입혀 사용)
    private static final Map<String, Integer> ICONS = new HashMap<>();
    static {
        ICONS.put(AD_FOLDER, R.drawable.ic_cat_ad);
        ICONS.put("금융", R.drawable.ic_cat_finance);
        ICONS.put("부동산", R.drawable.ic_cat_realestate);
        ICONS.put("결제·쇼핑", R.drawable.ic_cat_shopping);
        ICONS.put("배달·생활", R.drawable.ic_cat_delivery);
        ICONS.put("자동차·교통", R.drawable.ic_cat_transport);
        ICONS.put("구인·부업", R.drawable.ic_cat_jobs);
        ICONS.put(MESSENGER, R.drawable.ic_cat_messenger);
        ICONS.put("소셜", R.drawable.ic_cat_social);
        ICONS.put("콘텐츠·게임", R.drawable.ic_cat_content);
        ICONS.put("뉴스·포털", R.drawable.ic_cat_news);
        ICONS.put("공공·통신", R.drawable.ic_cat_public);
        ICONS.put("폰·사진·건강", R.drawable.ic_cat_phone);
        ICONS.put(OTHER, R.drawable.ic_cat_other);
    }

    static int icon(String folder) {
        Integer res = ICONS.get(folder);
        return res == null ? R.drawable.ic_cat_other : res;
    }

    static synchronized Rules get(Context c) {
        if (instance == null) instance = new Rules(c.getApplicationContext());
        return instance;
    }

    private Rules(Context c) {
        // 규칙 파일이 없어도 쓸 수 있는 기본 색
        levelColor.put("높음", 0xFFC8681C); levelColorDark.put("높음", 0xFFFF9F58); levelEmoji.put("높음", "🟠");
        levelColor.put("보통", 0xFF2F6FD6); levelColorDark.put("보통", 0xFF6EA8FF); levelEmoji.put("보통", "🔵");
        levelColor.put("낮음", 0xFF2E9457); levelColorDark.put("낮음", 0xFF62CC8C); levelEmoji.put("낮음", "🟢");
        levelColor.put("광고", 0xFF707078); levelColorDark.put("광고", 0xFFAEAEB6); levelEmoji.put("광고", "⚪");
        try {
            JSONObject root = new JSONObject(readAsset(c, "rules.json"));

            JSONObject a = root.getJSONObject("apps");
            for (Iterator<String> it = a.keys(); it.hasNext(); ) {
                String pkg = it.next();
                apps.put(pkg, a.getString(pkg));
            }

            addAll(important, root.getJSONObject("important").getJSONArray("keywords"));

            JSONObject ad = root.getJSONObject("ad");
            addAll(adMarkers, ad.getJSONArray("markers"));
            JSONArray cats = ad.getJSONArray("android_categories");
            for (int i = 0; i < cats.length(); i++) adAndroidCats.add(cats.getString(i));
            JSONObject kw = ad.getJSONObject("keywords");
            for (Iterator<String> it = kw.keys(); it.hasNext(); ) {
                String k = it.next();
                adKeywords.put(k, kw.getInt(k));
            }
            adThreshold = ad.optInt("threshold", 2);

            JSONObject folders = root.getJSONObject("folders");
            for (Iterator<String> it = folders.keys(); it.hasNext(); ) {
                String name = it.next();
                JSONObject f = folders.getJSONObject(name);
                List<String> list = new ArrayList<>();
                addAll(list, f.getJSONArray("keywords"));
                folderKeywords.put(name, list);
                folderActions.put(name, f.optString("action", BUNDLE));
                folderImportance.put(name, f.optString("importance", "낮음"));
            }

            JSONObject imp = root.optJSONObject("importance");
            if (imp != null) {
                JSONObject colors = imp.optJSONObject("colors");
                JSONObject emoji = imp.optJSONObject("emoji");
                JSONObject dark = imp.optJSONObject("colors_dark");
                JSONObject ta = imp.optJSONObject("tint_alpha");
                if (ta != null) {
                    tintLight = (float) ta.optDouble("light", tintLight);
                    tintDark = (float) ta.optDouble("dark", tintDark);
                }
                for (String lv : LEVELS) {
                    if (colors != null && colors.has(lv)) levelColor.put(lv, Color.parseColor(colors.getString(lv)));
                    if (dark != null && dark.has(lv)) levelColorDark.put(lv, Color.parseColor(dark.getString(lv)));
                    if (emoji != null && emoji.has(lv)) levelEmoji.put(lv, emoji.getString(lv));
                }
            }

            JSONObject keep = root.optJSONObject("keep");
            if (keep != null) {
                JSONArray kc = keep.optJSONArray("android_categories");
                if (kc != null) for (int i = 0; i < kc.length(); i++) keepCategories.add(kc.getString(i));
                JSONArray ka = keep.optJSONArray("apps");
                if (ka != null) for (int i = 0; i < ka.length(); i++) keepApps.add(ka.getString(i));
                JSONArray kk = keep.optJSONArray("keywords");
                if (kk != null) for (int i = 0; i < kk.length(); i++) keepKeywords.add(kk.getString(i));
            }

            JSONObject ank = root.optJSONObject("app_name_keywords");
            if (ank != null) for (Iterator<String> it = ank.keys(); it.hasNext(); ) {
                String f = it.next();
                JSONArray arr = ank.getJSONArray(f);
                List<String> l = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) l.add(arr.getString(i));
                appNameKeywords.put(f, l);
            }
            JSONObject acf = root.optJSONObject("app_category_fallback");
            if (acf != null) for (Iterator<String> it = acf.keys(); it.hasNext(); ) {
                String k = it.next();
                appCategoryFallback.put(k, acf.getString(k));
            }

            JSONObject fb = root.getJSONObject("android_category_fallback");
            for (Iterator<String> it = fb.keys(); it.hasNext(); ) {
                String k = it.next();
                androidFallback.put(k, fb.getString(k));
            }

            JSONObject kh = root.getJSONObject("kakao_channel_hint");
            for (Iterator<String> it = kh.keys(); it.hasNext(); ) {
                String name = it.next();
                List<String> list = new ArrayList<>();
                addAll(list, kh.getJSONArray(name));
                kakaoHint.put(name, list);
            }
        } catch (Exception ignored) {
            // 규칙 파일이 깨져도 앱은 돌아가게: 이 경우 광고 표기만으로 동작
        }
    }

    /** 폴더 이름 목록 (광고 폴더가 맨 앞). 알림 id·버튼 순서에 쓴다. */
    List<String> folderNames() {
        List<String> out = new ArrayList<>();
        out.add(AD_FOLDER);
        out.addAll(folderKeywords.keySet());
        return out;
    }

    // ---------- 중요도·색 ----------

    /** 폴더의 중요도. 사용자가 바꾼 값이 있으면 그 값. */
    String importance(Context c, String folder) {
        if (AD_FOLDER.equals(folder)) return "광고";
        String custom = Store.importance(c, folder);
        if (!custom.isEmpty()) return custom;
        String lv = folderImportance.get(folder);
        return lv == null ? "낮음" : lv;
    }

    int rank(Context c, String folder) {
        String lv = importance(c, folder);
        for (int i = 0; i < LEVELS.length; i++) if (LEVELS[i].equals(lv)) return i;
        return LEVELS.length;
    }

    static boolean isNight(Context c) {
        return (c.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** 진한 선·글자 색 (다크 모드에선 밝은 버전). */
    int color(Context c, String folder) {
        String lv = importance(c, folder);
        Integer col = (isNight(c) ? levelColorDark : levelColor).get(lv);
        return col == null ? 0xFF8E8E93 : col;
    }

    /** 라이트 팔레트의 진한 색 (알림창 그림처럼 모드와 상관없이 쓰는 곳). */
    int colorLight(Context c, String folder) {
        Integer col = levelColor.get(importance(c, folder));
        return col == null ? 0xFF707078 : col;
    }

    /** 배경 = 같은 색에 투명도만 준 것 (라이트 12%, 다크 18%). 어떤 바탕에도 자연스럽게 섞인다. */
    int tint(Context c, String folder) {
        return withAlpha(color(c, folder), isNight(c) ? tintDark : tintLight);
    }

    static int withAlpha(int color, float a) {
        return (color & 0x00FFFFFF) | (Math.round(a * 255) << 24);
    }

    /** 알람·통화·시스템처럼 버튼이 중요한 알림은 폴더로 옮기지 않는다. */
    boolean keep(String pkg, String androidCat) {
        return keep(pkg, androidCat, null);
    }

    /** 알람·통화·다운로드·스크린샷처럼 버튼이 중요한 알림은 폴더로 옮기지 않는다. */
    boolean keep(String pkg, String androidCat, String text) {
        if (keepApps.contains(pkg) || (androidCat != null && keepCategories.contains(androidCat))) return true;
        if (text != null) for (String k : keepKeywords) if (text.contains(k)) return true;
        return false;
    }

    String emoji(Context c, String folder) {
        String e = levelEmoji.get(importance(c, folder));
        return e == null ? "" : e;
    }

    String levelEmoji(String level) {
        String e = levelEmoji.get(level);
        return e == null ? "" : e;
    }

    /** 중요도 높은 순(같으면 기본 순서)으로 정렬한 폴더 목록 */
    List<String> sortedFolders(Context c) {
        List<String> names = folderNames();
        List<String> out = new ArrayList<>(names);
        out.sort((a, b) -> {
            int d = rank(c, a) - rank(c, b);
            return d != 0 ? d : names.indexOf(a) - names.indexOf(b);
        });
        return out;
    }

    Result classify(String pkg, String title, String all, String androidCat,
                    boolean messaging, List<String> extraAdKeywords) {
        return classify(pkg, null, null, title, all, androidCat, messaging, extraAdKeywords);
    }

    /**
     * @param appName 앱 이름 (예: 차덕) — 앱 분류표에 없는 앱도 이름으로 폴더 추정
     * @param appKind 안드로이드 앱 종류 (maps, game, news, social, audio, video, image) 또는 null
     */
    Result classify(String pkg, String appName, String appKind, String title, String all, String androidCat,
                    boolean messaging, List<String> extraAdKeywords) {
        Result r = new Result();

        // 1. 중요
        if (Classifier.isProtected(all) || containsAny(all, important)) {
            r.folder = IMPORTANT; r.ad = false; r.action = KEEP; r.reason = "중요 키워드";
            return r;
        }

        // 2. "(광고)" 표시가 붙은 알림은 카카오톡 채널 메시지여도 광고 (법적으로 붙는 표시라 오판 거의 없음)
        boolean marked = containsAny(all, adMarkers);

        // 3. 메신저 개인 대화
        String kakaoFolder = null;
        if (KAKAO_TALK.equals(pkg)) {
            kakaoFolder = bestMatch(title, kakaoHint);
            if (kakaoFolder == null && messaging && !marked && !kakaoChannelLike(title, all)) {
                r.folder = MESSENGER; r.ad = false; r.action = KEEP; r.reason = "카카오톡 대화";
                return r;
            }
        } else if (!marked && messaging) {   // 메일 앱 알림은 대화가 아니므로 메신저·메일 폴더로 묶음
            r.folder = MESSENGER; r.ad = false; r.action = KEEP; r.reason = "메신저";
            return r;
        }

        // 4. 광고
        r.ad = marked || Classifier.isAd(all, extraAdKeywords)
                || (androidCat != null && adAndroidCats.contains(androidCat))
                || adScore(all) >= adThreshold;

        // 5. 폴더
        String folder = kakaoFolder;
        String how = kakaoFolder != null ? "카카오 채널 이름" : null;
        if (folder == null && !KAKAO_TALK.equals(pkg)) {
            folder = apps.get(pkg);
            if (folder != null) how = "앱 분류표";
        }
        if (folder == null && appName != null && !KAKAO_TALK.equals(pkg)) {
            folder = bestMatch(appName, appNameKeywords);
            if (folder != null) how = "앱 이름";
        }
        if (folder == null) {
            folder = bestMatch(all, folderKeywords);
            if (folder != null) how = "내용 키워드";
        }
        if (folder == null && appKind != null) {
            folder = appCategoryFallback.get(appKind);
            if (folder != null) how = "앱 종류(" + appKind + ")";
        }
        if (folder == null && androidCat != null) {
            folder = androidFallback.get(androidCat);
            if (folder != null) how = "알림 종류(" + androidCat + ")";
        }
        if (folder == null) { folder = OTHER; how = "해당 없음"; }

        r.folder = folder;
        if (r.ad) {
            r.action = HIDE;
        } else {
            String act = folderActions.get(folder);
            r.action = act == null ? BUNDLE : act;
        }
        r.reason = how + (r.ad ? " + 광고 판별" : "");
        return r;
    }

    private static final java.util.regex.Pattern MASKED_NAME =
            java.util.regex.Pattern.compile("[가-힣A-Za-z]\\*+[가-힣A-Za-z]?\\s*(고객)?님");

    private static final java.util.regex.Pattern BRACKET =
            java.util.regex.Pattern.compile("\\[([^\\]]{2,20})\\]");

    /**
     * 카카오톡 채널(기업) 메시지 추정: 친구 대화와 알림 모양이 같아서 내용으로 구분.
     * 가려진 이름(황*경님), 수신거부·알림톡 안내, 보낸 이름이 대괄호 머리말로 다시 붙은 경우([NICE지키미]).
     * "[사진]" 같은 일반 대괄호는 보낸 이름과 다르므로 해당 안 됨.
     */
    static boolean kakaoChannelLike(String title, String text) {
        String t = text.trim();
        if (MASKED_NAME.matcher(t).find()
                || t.contains("수신거부") || t.contains("수신 거부") || t.contains("채널 추가")
                || t.contains("채널을 추가") || t.contains("알림톡") || t.contains("친구톡")) return true;
        if (title == null || title.trim().length() < 2) return false;
        String name = title.trim().toLowerCase();
        java.util.regex.Matcher m = BRACKET.matcher(t);
        while (m.find()) {
            String in = m.group(1).trim().toLowerCase();
            if (in.contains(name) || name.contains(in)) return true;
        }
        return false;
    }

    // ---------- 유틸 ----------

    private int adScore(String s) {
        int score = 0;
        for (Map.Entry<String, Integer> e : adKeywords.entrySet()) {
            if (s.contains(e.getKey())) score += e.getValue();
        }
        return score;
    }

    /** 키워드가 가장 많이 걸린 폴더. 없으면 null. */
    private static String bestMatch(String s, Map<String, List<String>> table) {
        String best = null;
        int bestHits = 0;
        for (Map.Entry<String, List<String>> e : table.entrySet()) {
            int hits = 0;
            for (String k : e.getValue()) if (!k.isEmpty() && s.contains(k)) hits++;
            if (hits > bestHits) { best = e.getKey(); bestHits = hits; }
        }
        return best;
    }

    private static boolean containsAny(String s, List<String> keys) {
        for (String k : keys) if (!k.isEmpty() && s.contains(k)) return true;
        return false;
    }

    private static void addAll(List<String> out, JSONArray arr) throws Exception {
        for (int i = 0; i < arr.length(); i++) out.add(arr.getString(i));
    }

    private static String readAsset(Context c, String name) throws Exception {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
