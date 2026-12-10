package com.marx.wxcall;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 跳到系统设置页之后，贴在屏幕底部的一张引导卡片。
 *
 * 参考网易叭哥说的做法：不是一闪而过的 Toast，而是一张能看清、能关掉、
 * 一直留在那儿直到用户回来的卡片。用 TYPE_APPLICATION_OVERLAY，需要
 * 「显示在其他应用上层」权限；没授权时 canDraw() 返回 false，调用方自动降级成长 Toast。
 *
 * 卡片本身只占底部一条，FLAG_NOT_TOUCH_MODAL 保证卡片以外的触摸能穿透到
 * 下面的系统设置页，用户可以正常点开关。
 */
public final class GuideOverlay {

    private static View shown;
    private static WindowManager wm;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Runnable AUTO_HIDE = new Runnable() {
        @Override public void run() { hide(); }
    };

    private static final int TEXT = 0xFF1C1917;
    private static final int SUB = 0xFF6B6560;
    private static final int LINE = 0xFFE8EAE8;
    private static final int GREEN = 0xFF2E9E6B;
    private static final int GREEN_SOFT = 0xFFE6F4EC;

    private GuideOverlay() {}

    public static boolean canDraw(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true;
        try { return Settings.canDrawOverlays(c); }
        catch (Throwable t) { return false; }
    }

    /** 打开「显示在其他应用上层」的系统开关页 */
    public static void openPermissionSettings(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) {
            try {
                Intent j = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + c.getPackageName()));
                j.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(j);
            } catch (Throwable ignored2) {}
        }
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

    /**
     * 显示引导卡片。
     * @return 是否真的显示了；false 表示没有悬浮窗权限，调用方应降级
     */
    public static synchronized boolean show(Context c, String title,
                                            String rowLabel, String note,
                                            final Intent reJump) {
        hide();
        if (!canDraw(c)) return false;
        final Context app = c.getApplicationContext();
        try {
            int d = dip(app, 1);
            wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return false;

            LinearLayout card = new LinearLayout(app);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(round(0xFFFFFFFF, dip(app, 20)));
            card.setPadding(dip(app, 18), dip(app, 16), dip(app, 18), dip(app, 16));
            card.setElevation(dip(app, 8));

            // 标题行 + 关闭 ×
            LinearLayout top = new LinearLayout(app);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView tv = new TextView(app);
            tv.setText(title);
            tv.setTextSize(15);
            tv.setTextColor(TEXT);
            tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            tv.setLineSpacing(dip(app, 3), 1f);
            top.addView(tv, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView close = new TextView(app);
            close.setText("×");
            close.setTextSize(24);
            close.setTextColor(SUB);
            close.setGravity(Gravity.CENTER);
            close.setMinWidth(dip(app, 34));
            close.setMinHeight(dip(app, 34));
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { hide(); }
            });
            top.addView(close);
            card.addView(top, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            // 模拟系统里那一行：图标 + 名称 + 右箭头
            LinearLayout row = new LinearLayout(app);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(round(0xFFF7F8F7, dip(app, 14)));
            GradientDrawable stroke = round(0xFFF7F8F7, dip(app, 14));
            stroke.setStroke(d, LINE);
            row.setBackground(stroke);
            row.setPadding(dip(app, 12), dip(app, 11), dip(app, 12), dip(app, 11));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dip(app, 12);

            LinearLayout badge = new LinearLayout(app);
            badge.setBackground(round(GREEN, dip(app, 10)));
            badge.setGravity(Gravity.CENTER);
            badge.setLayoutParams(new LinearLayout.LayoutParams(dip(app, 34), dip(app, 34)));
            LIcon glyph = new LIcon(app);
            glyph.type(LIcon.CHECK).color(Color.WHITE);
            glyph.setLayoutParams(new LinearLayout.LayoutParams(dip(app, 20), dip(app, 20)));
            badge.addView(glyph);
            row.addView(badge);

            TextView name = new TextView(app);
            name.setText(rowLabel);
            name.setTextSize(15);
            name.setTextColor(TEXT);
            name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            name.setPadding(dip(app, 12), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView chev = new TextView(app);
            chev.setText("›");
            chev.setTextSize(22);
            chev.setTextColor(GREEN);
            row.addView(chev);

            // 参考网易：这一行可以点，点了重新回到对应的系统设置页
            if (reJump != null) {
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        hide();
                        try {
                            Intent j = new Intent(reJump);
                            j.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            app.startActivity(j);
                        } catch (Throwable ignored) {}
                    }
                });
            }

            card.addView(row, rlp);

            // 安全承诺
            TextView nt = new TextView(app);
            nt.setText(note);
            nt.setTextSize(11);
            nt.setTextColor(SUB);
            nt.setLineSpacing(dip(app, 2), 1f);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            nlp.topMargin = dip(app, 10);
            card.addView(nt, nlp);

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
            lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
            lp.format = PixelFormat.TRANSLUCENT;
            lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            // MATCH_PARENT 时 x 不生效，左右留白改由 horizontalMargin 控制
            lp.horizontalMargin = (float) dip(app, 12)
                    / app.getResources().getDisplayMetrics().widthPixels;
            lp.y = dip(app, 12);

            wm.addView(card, lp);
            shown = card;
            H.removeCallbacks(AUTO_HIDE);
            H.postDelayed(AUTO_HIDE, 90000);   // 90 秒兜底，避免一直挂着
            return true;
        } catch (Throwable t) {
            shown = null;
            return false;
        }
    }

    /** 回到应用时调用；也用于权限变化后清掉残留 */
    public static synchronized void hide() {
        H.removeCallbacks(AUTO_HIDE);
        if (shown != null && wm != null) {
            try { wm.removeViewImmediate(shown); } catch (Throwable ignored) {}
        }
        shown = null;
    }
}
