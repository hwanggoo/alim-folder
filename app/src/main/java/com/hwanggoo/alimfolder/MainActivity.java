package com.hwanggoo.alimfolder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.format.DateUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 메인 화면: 로고·설정 / 작동 상태 / 상시 알림 정리 / 폴더 버튼 / 알림 목록.
 * 스위치·키워드·배터리 설정 등은 설정 화면(SettingsActivity)으로 옮김.
 */
public class MainActivity extends Activity
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    private Ui ui;
    private TextView statusView;
    private TextView permButton;
    private TextView countView;
    private TextView emptyView;
    private LinearLayout chipRow;
    private String selectedFolder; // null = 전체
    private final List<Store.Item> items = new ArrayList<>();
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new Ui(this);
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

    private int dp(float v) {
        return ui.dp(v);
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(12), dp(20), 0);
        root.setBackgroundColor(ui.bg);
        root.setFitsSystemWindows(true);

        // 헤더: 로고 + 이름 + 설정
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(8), 0, 0);
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(ui.logo(40));
        header.addView(logo, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView name = ui.label("알림 폴더", 24, ui.text, true);
        name.setPadding(dp(12), 0, 0, 0);
        header.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView gear = new ImageView(this);
        gear.setImageDrawable(ui.tinted(R.drawable.ic_settings, ui.text, 26));
        gear.setPadding(dp(9), dp(9), dp(9), dp(9));
        gear.setBackground(ui.round(ui.surface, 22));
        gear.setContentDescription("설정");
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        header.addView(gear, new LinearLayout.LayoutParams(dp(44), dp(44)));
        root.addView(header);

        statusView = ui.label("", 13, ui.good, true);
        statusView.setPadding(dp(2), dp(8), 0, dp(12));
        root.addView(statusView);

        permButton = ui.cardButton("알림 접근 권한 켜기");
        permButton.setTextColor(Color.WHITE);
        permButton.setBackground(ui.round(ui.accent, 16));
        permButton.setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(permButton, margins(0, 0, 0, 10));

        // 카드 버튼 두 개: 상시 알림 정리 / 앱별 폴더 지정
        LinearLayout cardsRow = new LinearLayout(this);
        cardsRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView ongoing = ui.cardButton("상시 알림 정리");
        ongoing.setOnClickListener(v -> showOngoing());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half.setMargins(0, 0, dp(5), 0);
        cardsRow.addView(ongoing, half);
        TextView appFolders = ui.cardButton("앱별 폴더 지정");
        appFolders.setOnClickListener(v -> AppFolders.show(this, this::reload));
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMargins(dp(5), 0, 0, 0);
        cardsRow.addView(appFolders, half2);
        root.addView(cardsRow);

        // 폴더 버튼 줄
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setClipToPadding(false);
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);
        root.addView(chipScroll, margins(0, 14, 0, 0));

        // 개수 + 모두 지우기
        LinearLayout countRow = new LinearLayout(this);
        countRow.setOrientation(LinearLayout.HORIZONTAL);
        countRow.setGravity(Gravity.CENTER_VERTICAL);
        countRow.setPadding(0, dp(14), 0, dp(2));
        countView = ui.label("", 17, ui.text, true);
        countRow.addView(countView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = ui.label("모두 지우기", 15, ui.accent, true);
        clear.setPadding(dp(10), dp(8), dp(4), dp(8));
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

        TextView hint = ui.label("누르면 원래 앱 열기 · 길게 누르면 삭제·폴더 바꾸기", 12, ui.sub, false);
        hint.setPadding(0, 0, 0, dp(6));
        root.addView(hint);

        emptyView = ui.label("아직 모인 알림이 없어요", 15, ui.sub, false);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(0, dp(40), 0, dp(40));
        root.addView(emptyView);

        ListView list = new ListView(this);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, dp(16));
        adapter = new ItemAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) ->
                AdListenerService.openItem(this, items.get(pos)));
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            Store.Item it = items.get(pos);
            new AlertDialog.Builder(this)
                    .setTitle(it.app)
                    .setItems(new String[]{"이 알림 삭제", ("com.kakao.talk".equals(it.pkg) && !it.title.isEmpty() ? "카톡 · " + it.title : it.app) + " 알림 폴더 바꾸기"}, (d, w) -> {
                        if (w == 0) {
                            Store.remove(this, it.id);
                            AdListenerService.forget(it.id);
                            AdListenerService.refreshFolder(this);
                        } else {
                            boolean kakao = "com.kakao.talk".equals(it.pkg) && !it.title.isEmpty();
                            AppFolders.pick(this, kakao ? it.pkg + "|" + it.title : it.pkg,
                                    kakao ? "카톡 · " + it.title : it.app, this::reload);
                        }
                    })
                    .show();
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private LinearLayout.LayoutParams margins(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(l), dp(t), dp(r), dp(b));
        return lp;
    }

    private void refreshStatus() {
        boolean listener = listenerEnabled(this);
        boolean post = Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                == PackageManager.PERMISSION_GRANTED;
        if (listener && post && AdListenerService.instance == null) {
            // 권한은 켜져 있는데 실제 감시가 안 붙어 있음 (재설치·업데이트 직후 삼성 등)
            statusView.setText("연결이 끊겨 있어요 · 다시 연결하는 중…");
            statusView.setTextColor(ui.bad);
            permButton.setText("다시 연결하기");
            permButton.setVisibility(View.VISIBLE);
            permButton.setOnClickListener(v -> reconnect(true));
            if (!autoTried) {
                autoTried = true;
                reconnect(false);
            }
        } else if (listener && post) {
            statusView.setText(Store.isEnabled(this) ? "✓ 작동 중" : "일시 정지됨 · 설정에서 켜기");
            statusView.setTextColor(Store.isEnabled(this) ? ui.good : ui.sub);
            permButton.setVisibility(View.GONE);
        } else if (!listener) {
            permButton.setText("알림 접근 권한 켜기");
            permButton.setOnClickListener(v -> startActivity(
                    new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            statusView.setText("알림 접근 권한이 꺼져 있어요 → '알림 폴더' 켜기");
            statusView.setTextColor(ui.bad);
            permButton.setVisibility(View.VISIBLE);
        } else {
            statusView.setText("알림 표시 권한이 없어 폴더 알림이 안 보여요 (설정 → 앱 → 알림 폴더 → 알림)");
            statusView.setTextColor(ui.bad);
            permButton.setVisibility(View.GONE);
        }
    }

    private boolean autoTried;

    /** 알림 감시 다시 붙이기. 1.5초 뒤에도 안 붙으면 권한 화면으로 안내. */
    private void reconnect(boolean byUser) {
        AdListenerService.hardRebind(this);
        statusView.postDelayed(() -> {
            refreshStatus();
            if (byUser && AdListenerService.instance == null) {
                new AlertDialog.Builder(this)
                        .setMessage("자동으로 다시 연결이 안 됐어요.\n알림 접근 화면에서 '알림 폴더'를 껐다가 다시 켜주세요.")
                        .setPositiveButton("열기", (d, w) -> startActivity(
                                new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                        .setNegativeButton("닫기", null)
                        .show();
            }
        }, 1500);
    }

    static boolean listenerEnabled(Context c) {
        String flat = Settings.Secure.getString(c.getContentResolver(),
                "enabled_notification_listeners");
        return flat != null && flat.contains(c.getPackageName());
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
        countView.setText((selectedFolder == null ? "전체" : selectedFolder) + " " + items.size() + "개");
        emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);

        chipRow.removeAllViews();
        addChip("전체 " + all.size(), null);
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > 0) addChip(e.getKey() + " " + e.getValue(), e.getKey());
        }
    }

    private void addChip(String label, String folder) {
        Rules rules = Rules.get(this);
        // 같은 색 계열: 선택 = 진한 배경 + 흰 글자, 미선택 = 같은 색에 투명도를 준 배경 + 진한 글자
        int deep = folder == null ? ui.sub : rules.color(this, folder);
        int light = folder == null ? Rules.withAlpha(ui.sub, ui.night ? 0.18f : 0.12f) : rules.tint(this, folder);
        boolean on = folder == null ? selectedFolder == null : folder.equals(selectedFolder);
        int fg = on ? (ui.night ? ui.bg : Color.WHITE) : deep;

        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(14);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setTextColor(fg);
        chip.setPadding(dp(14), dp(9), dp(14), dp(9));
        chip.setBackground(ui.round(on ? deep : light, 20));
        if (folder != null) {
            chip.setCompoundDrawables(ui.tinted(Rules.icon(folder), fg, 18), null, null, null);
            chip.setCompoundDrawablePadding(dp(6));
        }
        chip.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(8), 0);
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

    /**
     * 걸음 수·실행 중 표시 같은 상시 알림은 안드로이드가 다른 앱이 지우는 걸 막아둠.
     * 대신 목록을 보여주고, 누르면 그 알림 종류의 설정 화면으로 바로 보내 끌 수 있게 한다.
     */
    private void showOngoing() {
        if (AdListenerService.instance == null) {
            Toast.makeText(this, "알림 접근 권한을 먼저 켜주세요", Toast.LENGTH_SHORT).show();
            return;
        }
        List<StatusBarNotification> list = AdListenerService.ongoing(this);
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

    private void openChannelSettings(StatusBarNotification sbn) {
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

    /** 목록 한 줄: [옅은 타일 아이콘] 폴더 · 앱 · 시간 / 제목·내용 */
    private class ItemAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            ImageView icon;
            TextView head, body;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
                icon = (ImageView) row.getChildAt(0);
                LinearLayout col = (LinearLayout) row.getChildAt(1);
                head = (TextView) col.getChildAt(0);
                body = (TextView) col.getChildAt(1);
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(10), 0, dp(10));
                icon = new ImageView(MainActivity.this);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
                ilp.setMargins(0, 0, dp(14), 0);
                ilp.gravity = Gravity.TOP;
                row.addView(icon, ilp);
                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                head = ui.label("", 12, ui.sub, false);
                body = ui.label("", 15, ui.text, false);
                body.setMaxLines(3);
                body.setPadding(0, dp(2), 0, 0);
                col.addView(head);
                col.addView(body);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            Store.Item it = items.get(pos);
            Rules rules = Rules.get(MainActivity.this);
            String tag = it.ad ? "광고" + (it.category.isEmpty() || Rules.OTHER.equals(it.category) ? "" : "·" + it.category) : it.folder;
            String tone = it.ad ? Rules.AD_FOLDER : it.folder;
            int deep = rules.color(MainActivity.this, tone);
            int light = rules.tint(MainActivity.this, tone);
            icon.setImageDrawable(ui.tile(Rules.icon(tone), deep, light, 44, 26));
            SpannableString line = new SpannableString(tag + " · " + it.app + " · "
                    + DateUtils.getRelativeTimeSpanString(it.time));
            line.setSpan(new ForegroundColorSpan(deep), 0, tag.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            line.setSpan(new StyleSpan(Typeface.BOLD), 0, tag.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            head.setText(line);
            String b = it.title;
            if (!it.text.isEmpty()) b = b.isEmpty() ? it.text : b + "\n" + it.text;
            body.setText(b);
            return row;
        }
    }
}
