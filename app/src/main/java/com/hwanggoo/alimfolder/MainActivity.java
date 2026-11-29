package com.hwanggoo.alimfolder;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    private int inkSoft;   // 보조 글자색 (라이트: 진회색, 다크: 밝은 회색)
    private int neutral;   // '전체' 버튼 색
    private TextView statusView;
    private Button permButton;
    private TextView countView;
    private TextView emptyView;
    private LinearLayout chipRow;
    private String selectedFolder; // null = 전체
    private final List<Store.Item> items = new ArrayList<>();
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean night = Rules.isNight(this);
        inkSoft = night ? Color.rgb(0xC7, 0xC7, 0xCC) : Color.rgb(0x3A, 0x3A, 0x3C);
        neutral = night ? Color.rgb(0xAE, 0xAE, 0xB2) : Color.rgb(0x63, 0x63, 0x66);
        setContentView(buildUi());

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        AdListenerService.ensureChannel(this);
        selectedFolder = getIntent().getStringExtra(AdListenerService.EXTRA_FOLDER);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        selectedFolder = intent.getStringExtra(AdListenerService.EXTRA_FOLDER);
        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Store.prefs(this).registerOnSharedPreferenceChangeListener(this);
        refreshStatus();
        reload();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Store.prefs(this).unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (Store.KEY_ITEMS.equals(key)) runOnUiThread(this::reload);
    }

    // ---------- UI ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(8));
        root.setFitsSystemWindows(true);

        TextView title = new TextView(this);
        title.setText("📂 알림 폴더");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setPadding(0, dp(6), 0, dp(6));
        root.addView(statusView);

        permButton = new Button(this);
        permButton.setText("알림 접근 권한 켜기");
        permButton.setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(permButton);

        Button battery = new Button(this);
        battery.setText("배터리 최적화 예외 설정 (꺼짐 방지)");
        battery.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this, "설정 화면을 열 수 없어요", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(battery);

        Button ongoing = new Button(this);
        ongoing.setText("상시 알림 정리 (걸음 수 등)");
        ongoing.setOnClickListener(v -> showOngoing());
        root.addView(ongoing);

        Switch enabled = new Switch(this);
        enabled.setText("광고 알림을 광고 폴더에 모으기");
        enabled.setChecked(Store.isEnabled(this));
        enabled.setPadding(0, dp(8), 0, dp(8));
        enabled.setOnCheckedChangeListener((b, on) -> Store.setEnabled(this, on));
        root.addView(enabled);

        Switch categories = new Switch(this);
        categories.setText("광고 아닌 알림도 카테고리 폴더로 묶기 (금융·쇼핑 등)");
        categories.setChecked(Store.isCategoryEnabled(this));
        categories.setPadding(0, dp(4), 0, dp(8));
        categories.setOnCheckedChangeListener((b, on) -> {
            Store.setCategoryEnabled(this, on);
            Toast.makeText(this, on ? "새로 오는 알림부터 카테고리별로 묶어요" : "카테고리 묶기를 껐어요",
                    Toast.LENGTH_SHORT).show();
        });
        root.addView(categories);

        Button logButton = new Button(this);
        logButton.setText("최근 알림 분류 기록 보기");
        logButton.setOnClickListener(v -> showLog());
        root.addView(logButton);

        // 추가 키워드
        LinearLayout kwRow = new LinearLayout(this);
        kwRow.setOrientation(LinearLayout.HORIZONTAL);
        kwRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText kw = new EditText(this);
        kw.setHint("추가 키워드 (쉼표로 구분) 예: 올영세일, 포인트 받기");
        kw.setTextSize(14);
        kw.setSingleLine(true);
        kw.setText(Store.keywordsRaw(this));
        kwRow.addView(kw, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button kwSave = new Button(this);
        kwSave.setText("저장");
        kwSave.setOnClickListener(v -> {
            Store.setKeywords(this, kw.getText().toString());
            Toast.makeText(this, "키워드 저장됨 (새로 오는 알림부터 적용)", Toast.LENGTH_SHORT).show();
        });
        kwRow.addView(kwSave);
        root.addView(kwRow);

        // 폴더 선택 버튼 줄
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);
        root.addView(chipScroll);

        TextView legend = new TextView(this);
        legend.setText("🟠 높음  🔵 보통  🟢 낮음  ⚪ 광고 · 폴더 버튼을 길게 누르면 중요도 변경");
        legend.setTextSize(12);
        legend.setTextColor(Color.GRAY);
        legend.setPadding(0, dp(4), 0, 0);
        root.addView(legend);

        // 개수 + 모두 지우기
        LinearLayout countRow = new LinearLayout(this);
        countRow.setOrientation(LinearLayout.HORIZONTAL);
        countRow.setGravity(Gravity.CENTER_VERTICAL);
        countRow.setPadding(0, dp(8), 0, dp(4));
        countView = new TextView(this);
        countView.setTextSize(16);
        countView.setTypeface(Typeface.DEFAULT_BOLD);
        countRow.addView(countView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button clear = new Button(this);
        clear.setText("모두 지우기");
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(selectedFolder == null
                        ? "모든 폴더의 알림을 지울까요?"
                        : selectedFolder + " 폴더의 알림을 모두 지울까요?")
                .setPositiveButton("지우기", (d, w) -> {
                    if (selectedFolder == null) {
                        Store.clear(this);
                        AdListenerService.forget(null);
                    } else {
                        for (String id : Store.clearFolder(this, selectedFolder)) {
                            AdListenerService.forget(id);
                        }
                    }
                    AdListenerService.refreshFolder(this);
                })
                .setNegativeButton("취소", null)
                .show());
        countRow.addView(clear);
        root.addView(countRow);

        TextView hint = new TextView(this);
        hint.setText("누르면 원래 앱 열기 · 길게 누르면 삭제");
        hint.setTextSize(12);
        hint.setTextColor(Color.GRAY);
        root.addView(hint);

        emptyView = new TextView(this);
        emptyView.setText("아직 모인 알림이 없어요");
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(0, dp(32), 0, dp(32));
        emptyView.setTextColor(Color.GRAY);
        root.addView(emptyView);

        ListView list = new ListView(this);
        adapter = new ItemAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) ->
                AdListenerService.openItem(this, items.get(pos)));
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            Store.Item it = items.get(pos);
            Store.remove(this, it.id);
            AdListenerService.forget(it.id);
            AdListenerService.refreshFolder(this);
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void refreshStatus() {
        boolean listener = isListenerEnabled();
        boolean post = Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                == PackageManager.PERMISSION_GRANTED;
        if (listener && post) {
            statusView.setText("✅ 작동 중");
            statusView.setTextColor(Color.rgb(0x2E, 0x7D, 0x32));
            permButton.setVisibility(View.GONE);
        } else if (!listener) {
            statusView.setText("⚠️ 알림 접근 권한이 꺼져 있어요. 아래 버튼 → '알림 폴더' 켜기");
            statusView.setTextColor(Color.rgb(0xC6, 0x28, 0x28));
            permButton.setVisibility(View.VISIBLE);
        } else {
            statusView.setText("⚠️ 알림 표시 권한이 없어 폴더 알림이 안 보여요 (설정 → 앱 → 알림 폴더 → 알림)");
            statusView.setTextColor(Color.rgb(0xC6, 0x28, 0x28));
            permButton.setVisibility(View.GONE);
        }
    }

    private boolean isListenerEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(),
                "enabled_notification_listeners");
        return flat != null && flat.contains(getPackageName());
    }

    private void reload() {
        List<Store.Item> all = Store.load(this);
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String name : Rules.get(this).sortedFolders(this)) counts.put(name, 0);
        for (Store.Item it : all) {
            Integer n = counts.get(it.folder);
            counts.put(it.folder, n == null ? 1 : n + 1);
        }
        if (selectedFolder != null && counts.getOrDefault(selectedFolder, 0) == 0) selectedFolder = null;

        items.clear();
        for (Store.Item it : all) {
            if (selectedFolder == null || selectedFolder.equals(it.folder)) items.add(it);
        }
        adapter.notifyDataSetChanged();
        countView.setText((selectedFolder == null ? "전체" : selectedFolder + " 폴더") + " " + items.size() + "개");
        emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);

        chipRow.removeAllViews();
        addChip("전체 " + all.size(), null);
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > 0) addChip(e.getKey() + " " + e.getValue(), e.getKey());
        }
    }

    private void addChip(String label, String folder) {
        Rules rules = Rules.get(this);
        // 같은 색 계열: 선택 = 진한 배경 + 흰 글자, 미선택 = 옅은 배경 + 진한 글자
        int deep = folder == null ? neutral : rules.color(this, folder);
        int light = folder == null ? Rules.withAlpha(neutral, Rules.isNight(this) ? 0.18f : 0.12f) : rules.tint(this, folder);
        boolean on = folder == null ? selectedFolder == null : folder.equals(selectedFolder);
        int fg = on ? (Rules.isNight(this) ? Color.rgb(0x1C, 0x1C, 0x1E) : Color.WHITE) : deep;

        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(14);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setTextColor(fg);
        chip.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        bg.setColor(on ? deep : light);
        chip.setBackground(bg);
        if (folder != null) {
            chip.setCompoundDrawables(tinted(Rules.icon(folder), fg, 18), null, null, null);
            chip.setCompoundDrawablePadding(dp(6));
        }
        chip.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), dp(8), dp(2));
        chip.setLayoutParams(lp);

        chip.setOnClickListener(v -> {
            selectedFolder = folder;
            reload();
        });
        if (folder != null && !Rules.AD_FOLDER.equals(folder)) {
            chip.setOnLongClickListener(v -> {
                askImportance(folder);
                return true;
            });
        }
        chipRow.addView(chip);
    }

    /** 옅은 배경의 둥근 타일 위에 같은 계열 진한 선 아이콘. */
    private Drawable tile(int res, int deep, int light, int sizeDp, int iconDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(sizeDp) * 0.3f);
        bg.setColor(light);
        Drawable icon = getDrawable(res).mutate();
        icon.setTint(deep);
        android.graphics.drawable.LayerDrawable ld =
                new android.graphics.drawable.LayerDrawable(new Drawable[]{bg, icon});
        int inset = dp((sizeDp - iconDp) / 2);
        ld.setLayerInset(1, inset, inset, inset, inset);
        ld.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        return ld;
    }

    private Drawable tinted(int res, int color, int sizeDp) {
        Drawable d = getDrawable(res).mutate();
        d.setTint(color);
        d.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        return d;
    }

    /**
     * 걸음 수·실행 중 표시 같은 상시 알림은 안드로이드가 다른 앱이 지우는 걸 막아둠.
     * 대신 목록을 보여주고, 누르면 그 알림 종류의 설정 화면으로 바로 보내 끌 수 있게 한다.
     */
    private void showOngoing() {
        if (AdListenerService.instance == null) {
            Toast.makeText(this, "알림 접근 권한을 먼저 켜주세요", Toast.LENGTH_SHORT).show();
            return;
        }
        List<android.service.notification.StatusBarNotification> list = AdListenerService.ongoing(this);
        if (list.isEmpty()) {
            new AlertDialog.Builder(this).setMessage("지금 떠 있는 상시 알림이 없어요").setPositiveButton("확인", null).show();
            return;
        }
        String[] labels = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            android.app.Notification n = list.get(i).getNotification();
            CharSequence t = n.extras.getCharSequence(android.app.Notification.EXTRA_TITLE);
            labels[i] = AdListenerService.appLabel(this, list.get(i).getPackageName())
                    + (t == null || t.length() == 0 ? "" : "  ·  " + t);
        }
        new AlertDialog.Builder(this)
                .setTitle("상시 알림 " + list.size() + "개")
                .setItems(labels, (d, which) -> openChannelSettings(list.get(which)))
                .setNegativeButton("닫기", null)
                .show();
        Toast.makeText(this, "누르면 그 알림 설정으로 이동해요. 거기서 끄면 사라져요", Toast.LENGTH_LONG).show();
    }

    private void openChannelSettings(android.service.notification.StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        String ch = sbn.getNotification().getChannelId();
        try {
            Intent i = new Intent(ch != null ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                    : Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
            if (ch != null) i.putExtra(Settings.EXTRA_CHANNEL_ID, ch);
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, pkg));
            } catch (Exception e2) {
                Toast.makeText(this, "설정 화면을 열 수 없어요", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void askImportance(String folder) {
        Rules rules = Rules.get(this);
        String[] levels = {"높음", "보통", "낮음"};
        String[] labels = new String[levels.length];
        for (int i = 0; i < levels.length; i++) labels[i] = rules.levelEmoji(levels[i]) + " " + levels[i];
        new AlertDialog.Builder(this)
                .setTitle(folder + " 폴더 중요도 (지금: " + rules.importance(this, folder) + ")")
                .setItems(labels, (d, which) -> {
                    Store.setImportance(this, folder, levels[which]);
                    AdListenerService.refreshFolder(this);
                    reload();
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void showLog() {
        List<String> log = Store.loadLog(this);
        StringBuilder sb = new StringBuilder();
        if (log.isEmpty()) sb.append("아직 기록이 없어요. 알림이 오면 여기에 분류 결과가 쌓여요.");
        for (String l : log) sb.append(l).append("\n\n");
        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextIsSelectable(true);
        tv.setTextSize(13);
        tv.setPadding(dp(20), dp(12), dp(20), dp(12));
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("최근 알림 분류 기록")
                .setView(sv)
                .setPositiveButton("닫기", null)
                .show();
    }

    private class ItemAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            TextView head, body;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
                head = (TextView) row.getChildAt(0);
                body = (TextView) row.getChildAt(1);
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(4), dp(10), dp(4), dp(10));
                head = new TextView(MainActivity.this);
                head.setTextSize(12);
                head.setTextColor(Color.GRAY);
                body = new TextView(MainActivity.this);
                body.setTextSize(15);
                body.setMaxLines(3);
                row.addView(head);
                row.addView(body);
            }
            Store.Item it = items.get(pos);
            Rules rules = Rules.get(MainActivity.this);
            String tag = it.ad ? "광고" + (it.category.isEmpty() || Rules.OTHER.equals(it.category) ? "" : "·" + it.category) : it.folder;
            String tone = it.ad ? Rules.AD_FOLDER : it.folder;
            int deep = rules.color(MainActivity.this, tone);
            int light = rules.tint(MainActivity.this, tone);
            SpannableString line = new SpannableString(tag + "  ·  " + it.app + " · "
                    + DateUtils.getRelativeTimeSpanString(it.time));
            line.setSpan(new ForegroundColorSpan(deep), 0, tag.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            line.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, tag.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            head.setText(line);
            head.setTextColor(inkSoft);
            head.setCompoundDrawables(tile(Rules.icon(tone), deep, light, 26, 16), null, null, null);
            head.setCompoundDrawablePadding(dp(8));
            head.setGravity(Gravity.CENTER_VERTICAL);
            String b = it.title;
            if (!it.text.isEmpty()) b = b.isEmpty() ? it.text : b + "\n" + it.text;
            body.setText(b);
            return row;
        }
    }
}
