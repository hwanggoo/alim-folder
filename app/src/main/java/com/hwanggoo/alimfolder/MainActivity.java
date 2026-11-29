package com.hwanggoo.alimfolder;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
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
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    private TextView statusView;
    private Button permButton;
    private TextView countView;
    private TextView emptyView;
    private final List<Store.Item> items = new ArrayList<>();
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        AdListenerService.ensureChannel(this);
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

        Switch enabled = new Switch(this);
        enabled.setText("(광고) 알림을 폴더에 모으기");
        enabled.setChecked(Store.isEnabled(this));
        enabled.setPadding(0, dp(8), 0, dp(8));
        enabled.setOnCheckedChangeListener((b, on) -> Store.setEnabled(this, on));
        root.addView(enabled);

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
                .setMessage("폴더에 모인 광고 알림을 모두 지울까요?")
                .setPositiveButton("지우기", (d, w) -> {
                    Store.clear(this);
                    AdListenerService.forget(null);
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
        emptyView.setText("아직 모인 광고 알림이 없어요");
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
        items.clear();
        items.addAll(Store.load(this));
        adapter.notifyDataSetChanged();
        countView.setText("광고 폴더 " + items.size() + "개");
        emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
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
            head.setText(it.app + " · " + DateUtils.getRelativeTimeSpanString(it.time));
            String b = it.title;
            if (!it.text.isEmpty()) b = b.isEmpty() ? it.text : b + "\n" + it.text;
            body.setText(b);
            return row;
        }
    }
}
