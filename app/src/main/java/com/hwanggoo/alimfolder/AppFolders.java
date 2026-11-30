package com.hwanggoo.alimfolder;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 앱별 폴더 지정. 다른 앱의 알림에는 버튼을 붙일 수 없어서(안드로이드 제한),
 * 최근 알림을 보낸 앱 목록에서 골라 "이 앱 알림은 항상 ○○ 폴더로"를 정한다.
 */
final class AppFolders {
    private AppFolders() {}

    /** 최근 알림을 보낸 앱 목록 → 앱 선택 → 폴더 선택 */
    static void show(Activity a, Runnable changed) {
        List<String[]> apps = Store.seenApps(a);
        if (apps.isEmpty()) {
            new AlertDialog.Builder(a).setMessage("아직 기록된 앱이 없어요. 알림이 몇 개 오면 여기에 나타나요.")
                    .setPositiveButton("확인", null).show();
            return;
        }
        String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            String forced = Store.appFolder(a, apps.get(i)[0]);
            String now = forced == null ? apps.get(i)[2]
                    : Store.KEEP_AS_IS.equals(forced) ? "그대로 두기 (직접 지정)" : forced + " 폴더 (직접 지정)";
            labels[i] = apps.get(i)[1] + "  ·  " + now;
        }
        new AlertDialog.Builder(a)
                .setTitle("앱별 폴더 지정 · 최근 알림 보낸 앱")
                .setItems(labels, (d, w) -> pick(a, apps.get(w)[0], apps.get(w)[1], changed))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 한 앱의 폴더 고르기 */
    static void pick(Activity a, String pkg, String label, Runnable changed) {
        Rules rules = Rules.get(a);
        List<String> values = new ArrayList<>();
        List<String> names = new ArrayList<>();
        values.add(null);
        names.add("자동 분류 (기본)");
        values.add(Store.KEEP_AS_IS);
        names.add("폴더에 넣지 않기 (그대로 두기)");
        for (String f : rules.folderNames()) {
            if (Rules.IMPORTANT.equals(f)) continue;
            values.add(f);
            names.add(rules.emoji(a, f) + " " + f + " 폴더");
        }
        String cur = Store.appFolder(a, pkg);
        int checked = Math.max(0, values.indexOf(cur));
        new AlertDialog.Builder(a)
                .setTitle(label + " 알림은 항상")
                .setSingleChoiceItems(names.toArray(new String[0]), checked, (d, w) -> {
                    String f = values.get(w);
                    Store.setAppFolder(a, pkg, f);
                    if (f != null && !Store.KEEP_AS_IS.equals(f)) Store.moveApp(a, pkg, f); // 이미 모인 알림도 옮김
                    AdListenerService.reprocess(pkg);   // 지금 알림창에 떠 있는 알림도 바로 옮김
                    AdListenerService.refreshFolder(a);
                    Toast.makeText(a, label + " → " + names.get(w), Toast.LENGTH_SHORT).show();
                    d.dismiss();
                    if (changed != null) changed.run();
                })
                .setNegativeButton("취소", null)
                .show();
    }
}
