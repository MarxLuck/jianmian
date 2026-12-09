package com.marx.wxcall;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 纯文字教程：每个品牌一页，只写「去哪、点哪个」，不写原理。
 * 条目结构：{标题, 路径, 一句坑}；留着 images 的位置，以后补关键截图（裁到只剩入口那一块）。
 */
public class HelpActivity extends Activity {

    private static final String[] BRANDS = {"小米/澎湃", "vivo", "荣耀", "OPPO/一加", "三星", "其他"};

    private static final String[][][] BOOK = {
            {
                    {"① 允许应用获取权限",
                            "设置 → 应用设置 → 权限管理 → 右上角「⋮」→ 允许应用获取权限",
                            "开关发灰、写着「由受限设置控制」，就是这步没做"},
                    {"② 桌面快捷方式",
                            "设置 → 应用设置 → 权限管理 → 其他权限 → 桌面快捷方式 → 始终允许",
                            ""},
                    {"③ 无障碍",
                            "设置 → 更多设置 → 无障碍 → 已下载的应用 → 见一面 → 打开",
                            "开完会自动跳回本应用，不用一层层返回"},
                    {"④ 电池（可选）",
                            "设置 → 应用设置 → 见一面 → 省电策略 → 无限制",
                            ""},
            },
            {
                    {"① 允许应用获取权限",
                            "设置 → 应用与权限 → 权限管理 → 右上角「⋮」→ 允许应用获取权限",
                            "有的版本没有这一项，直接看下一步"},
                    {"② 桌面快捷方式",
                            "设置 → 应用与权限 → 权限管理 → 桌面快捷方式 → 允许",
                            ""},
                    {"③ 无障碍",
                            "设置 → 快捷与辅助 → 无障碍 → 已下载的服务 → 见一面 → 打开",
                            "开完会自动跳回本应用"},
                    {"④ 后台（可选）",
                            "设置 → 电池 → 后台耗电管理 → 见一面 → 允许后台高耗电",
                            ""},
            },
            {
                    {"① 允许受限制的设置",
                            "设置 → 应用 → 应用管理 → 见一面 → 右上角「⋮」→ 允许受限制的设置",
                            "有些版本在「权限」分组里"},
                    {"② 桌面快捷方式",
                            "设置 → 应用 → 权限管理 → 桌面快捷方式 → 允许",
                            ""},
                    {"③ 无障碍",
                            "设置 → 辅助功能 → 无障碍 → 已安装的服务 → 见一面 → 打开",
                            "开完会自动跳回本应用"},
                    {"④ 启动管理（可选）",
                            "设置 → 应用 → 应用启动管理 → 见一面 → 手动管理，三项都打开",
                            ""},
            },
            {
                    {"① 允许受限制的设置",
                            "设置 → 应用 → 应用管理 → 见一面 → 右上角「⋮」→ 允许受限制的设置",
                            ""},
                    {"② 桌面快捷方式",
                            "设置 → 应用 → 权限管理 → 桌面快捷方式 → 允许",
                            ""},
                    {"③ 无障碍",
                            "设置 → 系统设置（或其他设置）→ 无障碍 → 已下载的服务 → 见一面 → 打开",
                            "开完会自动跳回本应用"},
                    {"④ 自启动（可选）",
                            "设置 → 应用 → 自启动管理 → 允许见一面",
                            ""},
            },
            {
                    {"① 桌面快捷方式",
                            "设置 → 应用程序 → 见一面 → 权限 → 桌面快捷方式 → 允许",
                            "部分机型没有这一项，跳过"},
                    {"② 无障碍",
                            "设置 → 辅助功能 → 已安装的服务 → 见一面 → 打开",
                            "开完会自动跳回本应用"},
                    {"③ 电池（可选）",
                            "设置 → 电池 → 后台使用限制 → 从不休眠的应用 → 加入见一面",
                            ""},
            },
            {
                    {"① 无障碍",
                            "设置里搜「无障碍」→ 已下载的服务 / 已安装的应用 → 见一面 → 打开",
                            ""},
                    {"② 桌面快捷方式",
                            "设置里搜「桌面快捷方式」→ 允许",
                            ""},
                    {"③ 开关是灰的怎么办",
                            "回上一级找「⋮」菜单里的「允许受限制的设置 / 允许应用获取权限」，打开它再回来",
                            ""},
            },
    };

    private LinearLayout content;
    private TextView[] tabs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        int pad = dip(16);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("怎么开权限（按品牌看）");
        title.setTextSize(20);
        title.setTextColor(Color.rgb(20, 20, 20));
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("每一项只写「去哪、点哪个」。开完按返回键回来，第 1 页会自动打勾。");
        desc.setTextSize(12);
        desc.setTextColor(Color.rgb(120, 120, 120));
        desc.setPadding(0, dip(6), 0, dip(10));
        root.addView(desc);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabs = new TextView[BRANDS.length];
        for (int i = 0; i < BRANDS.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(BRANDS[i]);
            t.setTextSize(14);
            t.setTextColor(Color.rgb(90, 90, 90));
            t.setPadding(dip(12), dip(8), dip(12), dip(8));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(idx);
                }
            });
            tabs[i] = t;
            tabRow.addView(t);
        }
        hs.addView(tabRow);
        root.addView(hs);

        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dip(10), 0, dip(30));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        int start = detectBrand();
        show(start);
        if (start > 0) {
            TextView warn = new TextView(this);
            warn.setText("没识别出小米/澎湃，先按上面这台机器对得上的那一页看。");
            warn.setTextSize(12);
            warn.setTextColor(Color.rgb(150, 100, 30));
            warn.setPadding(0, dip(4), 0, dip(8));
            content.addView(warn);
        }
    }

    /** 认本机品牌：澎湃优先看版本号属性，其次看厂商 */
    private int detectBrand() {
        String brand = (android.os.Build.BRAND + " " + android.os.Build.MANUFACTURER).toLowerCase();
        String miui = "";
        try {
            Class<?> c = Class.forName("android.os.SystemProperties");
            java.lang.reflect.Method m = c.getMethod("get", String.class);
            miui = String.valueOf(m.invoke(null, "ro.miui.ui.version.name"));
        } catch (Throwable ignored) {
        }
        if (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
                || (miui != null && miui.length() > 0 && !miui.equals("null"))) {
            return 0;
        }
        if (brand.contains("vivo") || brand.contains("iqoo")) return 1;
        if (brand.contains("honor")) return 2;
        if (brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme")) return 3;
        if (brand.contains("samsung")) return 4;
        return 5;
    }

    private void show(int idx) {
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == idx;
            tabs[i].setTextColor(on ? Color.rgb(0, 110, 200) : Color.rgb(110, 110, 110));
            tabs[i].setBackgroundColor(on ? Color.rgb(232, 242, 253) : Color.TRANSPARENT);
        }
        content.removeAllViews();
        if (idx < 0 || idx >= BOOK.length) return;
        for (String[] item : BOOK[idx]) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dip(12), dip(10), dip(12), dip(10));
            box.setBackgroundColor(Color.rgb(246, 248, 250));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dip(8);
            box.setLayoutParams(lp);

            TextView h = new TextView(this);
            h.setText(item[0]);
            h.setTextSize(15);
            h.setTextColor(Color.rgb(20, 20, 20));
            box.addView(h);

            TextView path = new TextView(this);
            path.setText(item[1]);
            path.setTextSize(14);
            path.setTextColor(Color.rgb(40, 40, 40));
            path.setPadding(0, dip(4), 0, 0);
            box.addView(path);

            if (item.length > 2 && item[2].length() > 0) {
                TextView note = new TextView(this);
                note.setText(item[2]);
                note.setTextSize(12);
                note.setTextColor(Color.rgb(170, 100, 20));
                note.setPadding(0, dip(4), 0, 0);
                box.addView(note);
            }
            // 以后加图：在这里给 box 加一个 ImageView，只放裁好的入口截图
            content.addView(box);
        }
    }

    private int dip(int v) {
        return (int) (getResources().getDisplayMetrics().density * v);
    }
}
