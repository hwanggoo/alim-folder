package com.hwanggoo.alimfolder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** 설정: 권한·배터리 / 정리 방식 스위치 / 광고 키워드 / 분류 기록. */
public class SettingsActivity extends Activity {

    private Ui ui;
    private TextView permState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new Ui(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(ui.bg);
        scroll.setFitsSystemWindows(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(28));
        scroll.addView(root);

        // 헤더
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, ui.dp(8), 0, ui.dp(12));
        ImageView back = new ImageView(this);
        back.setImageDrawable(ui.tinted(R.drawable.ic_back, ui.text, 24));
        back.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10));
        back.setBackground(ui.round(ui.surface, 22));
        back.setContentDescription("뒤로");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        TextView title = ui.label("설정", 24, ui.text, true);
        title.setPadding(ui.dp(14), 0, 0, 0);
        header.addView(title);
        root.addView(header);

        // 정리 방식
        section(root, "정리 방식");
        LinearLayout g1 = group(root);
        Switch enabled = toggle(g1, "광고 알림 모으기", "광고는 조용히 광고 폴더로", Store.isEnabled(this));
        enabled.setOnCheckedChangeListener((b, on) -> Store.setEnabled(this, on));
        divider(g1);
        Switch cat = toggle(g1, "카테고리 폴더로 묶기", "광고 아닌 알림도 금융·쇼핑 등 폴더로", Store.isCategoryEnabled(this));
        cat.setOnCheckedChangeListener((b, on) -> {
            Store.setCategoryEnabled(this, on);
            Toast.makeText(this, on ? "새로 오는 알림부터 카테고리별로 묶어요" : "카테고리 묶기를 껐어요",
                    Toast.LENGTH_SHORT).show();
        });
        TextView note = ui.label("모든 알림을 폴더로 정리해요. 예외: 친구와의 대화, 인증번호·결제 승인, 알람·통화·다운로드·스크린샷.\n폴더 버튼을 길게 누르면 중요도(색)를 바꿀 수 있어요.", 12, ui.sub, false);
        note.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), 0);
        root.addView(note);

        section(root, "앱별 폴더");
        LinearLayout gA = group(root);
        row(gA, "앱별 폴더 지정", "이 앱 알림은 항상 ○○ 폴더로 · 그대로 두기").setOnClickListener(v -> AppFolders.show(this, null));

        // 광고 키워드
        section(root, "광고로 볼 단어 추가");
        LinearLayout g2 = group(root);
        LinearLayout kwRow = new LinearLayout(this);
        kwRow.setGravity(Gravity.CENTER_VERTICAL);
        kwRow.setPadding(ui.dp(16), ui.dp(6), ui.dp(10), ui.dp(6));
        EditText kw = new EditText(this);
        kw.setHint("쉼표로 구분 · 예: 올영세일, 포인트 받기");
        kw.setTextSize(14);
        kw.setSingleLine(true);
        kw.setTextColor(ui.text);
        kw.setHintTextColor(ui.sub);
        kw.setBackground(null);
        kw.setText(Store.keywordsRaw(this));
        kwRow.addView(kw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView save = ui.label("저장", 15, ui.accent, true);
        save.setPadding(ui.dp(12), ui.dp(10), ui.dp(8), ui.dp(10));
        save.setOnClickListener(v -> {
            Store.setKeywords(this, kw.getText().toString());
            Toast.makeText(this, "저장됨 (새로 오는 알림부터 적용)", Toast.LENGTH_SHORT).show();
        });
        kwRow.addView(save);
        g2.addView(kwRow);

        // 권한
        section(root, "권한 · 꺼짐 방지");
        LinearLayout g3 = group(root);
        View perm = row(g3, "알림 접근 권한", "");
        permState = (TextView) ((LinearLayout) ((LinearLayout) perm).getChildAt(0)).getChildAt(1);
        perm.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        divider(g3);
        row(g3, "배터리 최적화 예외", "꺼지지 않게 예외로 설정").setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this, "설정 화면을 열 수 없어요", Toast.LENGTH_SHORT).show();
            }
        });

        // 기록
        section(root, "기록");
        LinearLayout g4 = group(root);
        row(g4, "최근 알림 분류 기록", "어떤 알림이 어느 폴더로 갔는지").setOnClickListener(v -> showLog());

        TextView ver = ui.label("알림 폴더 v" + versionName(), 12, ui.sub, false);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, ui.dp(24), 0, 0);
        root.addView(ver);

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean on = MainActivity.listenerEnabled(this);
        permState.setText(on ? "켜짐" : "꺼짐 · 눌러서 켜기");
        permState.setTextColor(on ? ui.good : ui.bad);
    }

    private String versionName() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName + " (빌드 " + pi.versionCode + ")";
        } catch (Exception e) {
            return "";
        }
    }

    private void section(LinearLayout root, String name) {
        TextView t = ui.label(name, 13, ui.sub, true);
        t.setPadding(ui.dp(6), ui.dp(22), 0, ui.dp(8));
        root.addView(t);
    }

    private LinearLayout group(LinearLayout root) {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(ui.round(ui.surface, 18));
        root.addView(g);
        return g;
    }

    private void divider(LinearLayout g) {
        View d = new View(this);
        d.setBackgroundColor(Rules.withAlpha(ui.sub, 0.18f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.setMargins(ui.dp(16), 0, ui.dp(16), 0);
        g.addView(d, lp);
    }

    private LinearLayout texts(String t1, String t2) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(ui.label(t1, 16, ui.text, false));
        TextView s = ui.label(t2, 12, ui.sub, false);
        s.setPadding(0, ui.dp(2), 0, 0);
        col.addView(s);
        return col;
    }

    private Switch toggle(LinearLayout g, String t1, String t2, boolean checked) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(ui.dp(16), ui.dp(14), ui.dp(12), ui.dp(14));
        r.addView(texts(t1, t2), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch s = new Switch(this);
        s.setChecked(checked);
        r.addView(s);
        r.setOnClickListener(v -> s.toggle());
        g.addView(r);
        return s;
    }

    private View row(LinearLayout g, String t1, String t2) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        r.addView(texts(t1, t2), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = ui.label("›", 22, ui.sub, false);
        r.addView(arrow);
        r.setClickable(true);
        g.addView(r);
        return r;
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
        tv.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12));
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("최근 알림 분류 기록")
                .setView(sv)
                .setPositiveButton("닫기", null)
                .show();
    }
}
