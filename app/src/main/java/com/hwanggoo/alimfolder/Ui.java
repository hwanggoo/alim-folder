package com.hwanggoo.alimfolder;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.widget.TextView;

/** 화면 공통 색·모양 (라이트/다크). 광고 영상과 같은 디자인 톤. */
final class Ui {
    final Context c;
    final boolean night;
    final int bg, text, sub, surface, accent, good, bad;

    Ui(Context c) {
        this.c = c;
        night = Rules.isNight(c);
        bg = night ? Color.rgb(0x1C, 0x1C, 0x1E) : Color.rgb(0xFA, 0xFA, 0xFB);
        text = night ? Color.rgb(0xF2, 0xF2, 0xF7) : Color.rgb(0x1C, 0x1C, 0x1E);
        sub = night ? Color.rgb(0xAE, 0xAE, 0xB2) : Color.rgb(0x63, 0x63, 0x66);
        surface = night ? Color.rgb(0x2C, 0x2C, 0x2E) : Color.rgb(0xEF, 0xEF, 0xF2);
        accent = night ? 0xFF6EA8FF : 0xFF2F6FD6;
        good = night ? 0xFF62CC8C : 0xFF2E9457;
        bad = night ? 0xFFFF6B6B : 0xFFC62828;
    }

    int dp(float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    GradientDrawable round(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    /** 둥근 옅은 타일 + 같은 계열 선 아이콘. */
    Drawable tile(int res, int deep, int light, int sizeDp, int iconDp) {
        GradientDrawable back = new GradientDrawable();
        back.setCornerRadius(dp(sizeDp) * 0.3f);
        back.setColor(light);
        Drawable icon = c.getDrawable(res).mutate();
        icon.setTint(deep);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{back, icon});
        int inset = dp((sizeDp - iconDp) / 2f);
        ld.setLayerInset(1, inset, inset, inset, inset);
        ld.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        return ld;
    }

    /** 앱 로고: 옅은 파랑 타일 + 진한 파랑 폴더 + 주황 점. */
    Drawable logo(int sizeDp) {
        int s = dp(sizeDp);
        GradientDrawable back = new GradientDrawable();
        back.setCornerRadius(s * 0.28f);
        back.setColor(0xFFE7F0FF);
        Drawable icon = c.getDrawable(R.drawable.ic_folder).mutate();
        icon.setTint(0xFF2F6FD6);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(0xFFE08A3C);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{back, icon, dot});
        int in = Math.round(s * 0.19f);
        ld.setLayerInset(1, in, in, in, in);
        int d = Math.round(s * 0.17f);
        int left = Math.round(s * 0.70f), top = Math.round(s * 0.17f);
        ld.setLayerInset(2, left, top, s - left - d, s - top - d);
        ld.setBounds(0, 0, s, s);
        return ld;
    }

    Drawable tinted(int res, int color, int sizeDp) {
        Drawable d = c.getDrawable(res).mutate();
        d.setTint(color);
        d.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        return d;
    }

    /** 카드형 버튼 (회색 기본 버튼 대신). */
    TextView cardButton(String label) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTextSize(15);
        b.setTextColor(text);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(52));
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        b.setBackground(round(surface, 16));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    TextView label(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
}
