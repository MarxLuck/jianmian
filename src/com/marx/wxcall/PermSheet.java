package com.marx.wxcall;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 权限引导用的底部弹窗（贴着屏幕下沿，圆角白卡）。
 *
 * 参考网易叭哥说的语音权限引导：先用一句话讲清「为什么需要」，再给一行
 * 带开关的示意，最后一个「去开启」按钮。用户在这个弹窗里就能决定，
 * 不用先跳到系统页再自己找开关。
 *
 * 两种用法：
 *  - runtimeAction != null：这一项能直接用系统弹窗拿权限（如桌面快捷方式），
 *    点「去开启」就调 requestPinShortcut，不跳任何设置页。
 *  - jumpAction != null：Android 硬性要求跳系统设置（无障碍 / 受限设置 / 悬浮窗），
 *    点「去开启」才跳，且用途说明已经先讲清楚了。
 */
public final class PermSheet {

    // 与 ConfigActivity 统一的设计 token
    // 色号与尺寸统一来自 Ui.java
    private static final int TEXT = Ui.TEXT;
    private static final int SUB = Ui.SUB;
    private static final int LINE = Ui.LINE;
    private static final int GREEN = Ui.PRIMARY;
    private static final int CARD = Ui.CARD;
    private static final int BG = Ui.BG;
    private static final int R_CARD = Ui.R_CARD;
    private static final int F_TITLE = Ui.F_TITLE, F_BODY = Ui.F_BODY,
            F_SUB = Ui.F_SUB, F_BTN = Ui.F_BTN;
    private PermSheet() {}

    public interface Action { void run(); }

    public static void show(Activity act, String title, String usage,
                            String rowLabel, String btnText,
                            boolean runtime, final Action onGo) {
        try {
            Dialog d = new Dialog(act, android.R.style.Theme_Material_Light_NoActionBar);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            d.setContentView(build(act, d, title, usage, rowLabel, btnText, runtime, onGo));
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.WRAP_CONTENT);
                w.setGravity(Gravity.BOTTOM);
                w.setDimAmount(0.45f);
                w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            }
            d.setCancelable(true);
            d.setCanceledOnTouchOutside(true);
            d.show();
        } catch (Throwable ignored) {}
    }

    private static int dip(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r);
        return g;
    }

    private static TextView tv(Context c, String s, int size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dip(c, 3), 1f);
        return t;
    }

    private static View build(final Context c, final Dialog d, String title, String usage,
                              String rowLabel, String btnText, boolean runtime,
                              final Action onGo) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, dip(c, R_CARD)));
        card.setPadding(dip(c, 20), dip(c, 20), dip(c, 20), dip(c, 18));

        // 顶部小把手，提示这是可以关掉的底部面板
        View handle = new View(c);
        handle.setBackground(round(Ui.SHEET_HANDLE, dip(c, 3)));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dip(c, 42), dip(c, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dip(c, 14);
        card.addView(handle, hlp);

        // 标题
        TextView t = tv(c, title, F_TITLE + 3, TEXT, true);
        t.setGravity(Gravity.CENTER);
        card.addView(t, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // 用途说明（对应参考图 1 弹窗上方那句话）
        TextView u = tv(c, usage, F_SUB, SUB, false);
        u.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dip(c, 10);
        ulp.bottomMargin = dip(c, 16);
        card.addView(u, ulp);

        // 带开关的一行（对应参考图 2 的「麦克风」行）
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable rs = round(BG, dip(c, R_CARD));
        rs.setStroke(1, LINE);
        row.setBackground(rs);
        row.setPadding(dip(c, 14), dip(c, 13), dip(c, 14), dip(c, 13));

        LinearLayout badge = new LinearLayout(c);
        badge.setBackground(round(GREEN, dip(c, 12)));
        badge.setGravity(Gravity.CENTER);
        badge.setLayoutParams(new LinearLayout.LayoutParams(dip(c, 32), dip(c, 32)));
        LIcon glyph = new LIcon(c);
        glyph.type(LIcon.CHECK).color(Color.WHITE);
        glyph.setLayoutParams(new LinearLayout.LayoutParams(dip(c, 19), dip(c, 19)));
        badge.addView(glyph);
        row.addView(badge);

        TextView name = tv(c, rowLabel, F_TITLE, TEXT, true);
        name.setPadding(dip(c, 12), 0, 0, 0);
        row.addView(name, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        // 橙色开关示意（未开启态）
        LinearLayout sw = new LinearLayout(c);
        sw.setBackground(round(GREEN, dip(c, 13)));
        sw.setLayoutParams(new LinearLayout.LayoutParams(dip(c, 46), dip(c, 27)));
        View knob = new View(c);
        knob.setBackground(round(Color.WHITE, dip(c, 11)));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(dip(c, 21), dip(c, 21));
        klp.gravity = Gravity.CENTER_VERTICAL;
        klp.leftMargin = dip(c, 3);
        sw.addView(knob, klp);
        row.addView(sw);

        card.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // 一句话区分「系统弹窗直接给」和「需要去系统设置开」
        TextView hint = tv(c, runtime
                        ? "点下面的按钮，系统会直接弹确认框，点「添加」就行"
                        : "安卓要求在系统设置里手动开一次，点下面的按钮直接过去",
                F_SUB, runtime ? GREEN : SUB, false);
        LinearLayout.LayoutParams hlp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp2.topMargin = dip(c, 12);
        hint.setGravity(Gravity.CENTER);
        card.addView(hint, hlp2);

        // 底部深色大按钮
        TextView go = tv(c, btnText, F_BTN, Color.WHITE, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(round(TEXT, dip(c, R_CARD)));
        go.setPadding(dip(c, 16), dip(c, 15), dip(c, 16), dip(c, 15));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.topMargin = dip(c, 18);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                if (onGo != null) {
                    try { onGo.run(); } catch (Throwable ignored) {}
                }
            }
        });
        card.addView(go, glp);

        // 暂不
        TextView skip = tv(c, "暂不", F_SUB, SUB, false);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(0, dip(c, 12), 0, dip(c, 2));
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        card.addView(skip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        return card;
    }
}
