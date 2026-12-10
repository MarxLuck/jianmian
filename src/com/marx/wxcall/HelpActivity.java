package com.marx.wxcall;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 纯文字教程：每个品牌一页，只写「去哪、点哪个」，不写原理。
 * 条目结构：{标题, 路径, 一句坑}；留着 images 的位置，以后补关键截图（裁到只剩入口那一块）。
 */
public class HelpActivity extends Activity {

    private static final String[] BRANDS =
            {"小米/澎湃", "vivo/iQOO", "荣耀/华为", "OPPO/一加", "三星", "其他"};

    // 每页底部固定的品牌标识（官方 logo，顺序同 BRANDS）。一页可以挂多个：荣耀/华为两个牌子共用一页。
    // 「其他」没有统一标识，空数组表示不显示底栏。
    private static final int[][] LOGO = {
            {R.drawable.logo_xiaomi},
            {R.drawable.logo_vivo},
            {R.drawable.logo_honor, R.drawable.logo_huawei},
            {R.drawable.logo_oppo},
            {R.drawable.logo_samsung},
            {},
    };

    // 每一页：{标题, 路径, 补充说明}。找不到菜单时统一建议用设置顶部搜索框。
    private static final String[][][] BOOK = {
            {
                    {"① 允许应用获取权限",
                            "设置 → 应用设置 → 权限管理 → 右上角「⋮」→ 允许应用获取权限",
                            "这是 Android 13+ 侧载 APK 的「受限设置」在澎湃上的叫法；开关发灰就是没做这步"},
                    {"② 无障碍",
                            "设置 → 更多设置 → 无障碍 → 已下载的应用 → 见一面 → 打开",
                            "列表也可能叫「已下载的服务」，有的版本多一层「通用」；开完会自动跳回本应用"},
                    {"③ 桌面快捷方式",
                            "不用进设置页：应用内点「放到桌面」→ 系统弹确认框 → 点「添加」",
                            ""},
                    {"④ 电池（可选）",
                            "设置 → 应用设置 → 见一面 → 省电策略 → 无限制",
                            ""},
            },
            {
                    {"① 允许受限制的设置",
                            "设置 → 应用与权限 → 权限管理 → 右上角「⋮」→ 允许受限制的设置",
                            "找不到就走通用解法：设置 → 应用 → 见一面 → 右上角「⋮」→ 允许受限制的设置"},
                    {"② 无障碍",
                            "设置 → 快捷与辅助 → 无障碍 → 已下载的服务 → 见一面 → 打开",
                            "少数版本写作「已安装的服务」；旧 Funtouch OS 入口叫「更多设置」"},
                    {"③ 桌面快捷方式",
                            "不用进设置页：应用内点「放到桌面」→ 系统弹确认框 → 点「添加」",
                            ""},
                    {"④ 后台（可选）",
                            "设置 → 电池 → 后台耗电管理 → 见一面 → 允许后台高耗电",
                            ""},
            },
            {
                    {"① 允许受限制的设置",
                            "设置 → 应用 → 应用管理 → 见一面 → 右上角「⋮」→ 允许受限制的设置",
                            "HarmonyOS 4.2+ 层级较深，直接在设置顶部搜「特殊访问权限」更快"},
                    {"② 无障碍",
                            "设置 → 辅助功能 → 无障碍 → 已安装的服务 → 见一面 → 打开",
                            "HarmonyOS 5 及以上入口叫「关怀和无障碍」；HarmonyOS NEXT 未开放第三方无障碍"},
                    {"③ 桌面快捷方式",
                            "不用进设置页：应用内点「放到桌面」→ 系统弹确认框 → 点「添加」",
                            ""},
                    {"④ 启动管理（可选）",
                            "设置 → 应用和服务 → 应用启动管理 → 见一面 → 关自动管理，三项都允许",
                            ""},
            },
            {
                    {"① 允许受限制的设置",
                            "设置 → 应用 → 应用管理 → 见一面 → 右上角「⋮」→ 允许受限制的设置",
                            "ColorOS 14+ 也可从 设置 → 安全中心 → 权限管理 → 特殊权限 进入"},
                    {"② 无障碍",
                            "设置 → 其他设置 → 无障碍 → 已安装的服务 → 见一面 → 打开",
                            "ColorOS 12 入口是「系统设置」；ColorOS 7–11 列表叫「已下载的应用」"},
                    {"③ 桌面快捷方式",
                            "不用进设置页：应用内点「放到桌面」→ 系统弹确认框 → 点「添加」",
                            ""},
                    {"④ 后台（可选）",
                            "设置 → 应用 → 应用管理 → 见一面 → 耗电管理 → 允许完全后台行为",
                            ""},
            },
            {
                    {"① 允许受限制的设置",
                            "设置 → 应用程序 → 见一面 → 右上角「⋮」→ 允许受限制的设置",
                            "开关发灰、提示「受限设置」时做这一步"},
                    {"② 无障碍",
                            "设置 → 辅助功能 → 已安装的应用程序 → 见一面 → 打开",
                            "旧版 One UI / 部分机型写作「已安装的服务」"},
                    {"③ 桌面快捷方式",
                            "不用进设置页：应用内点「放到桌面」→ 系统弹确认框 → 点「添加」",
                            ""},
                    {"④ 电池（可选）",
                            "设置 → 电池和设备维护 → 电池 → 后台使用限制 → 从不休眠的应用",
                            ""},
            },
            {
                    {"① 无障碍",
                            "设置顶部搜「无障碍」→ 已下载的应用 / 已安装的服务 → 见一面 → 打开",
                            "各家菜单名差异大，用搜索比赌路径可靠"},
                    {"② 开关是灰的怎么办",
                            "设置 → 应用 → 见一面 → 右上角「⋮」→ 允许受限制的设置 → 验证锁屏密码",
                            "这是 Android 13+ 侧载 APK 的通用限制，所有品牌都一样；搜「受限」也能直达"},
                    {"③ 桌面快捷方式",
                            "不用进设置页：应用内点「放到桌面」→ 系统弹确认框 → 点「添加」",
                            ""},
            },
    };

    private LinearLayout content;
    private LinearLayout footer;
    private LinearLayout logoRow;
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
        content.setPadding(0, dip(10), 0, dip(16));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 底部固定条：一条淡分割线 + 当前品牌 logo，滚动时始终可见，方便一眼认牌子
        footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setBackgroundColor(Color.WHITE);

        View hairline = new View(this);
        hairline.setBackgroundColor(Ui.LINE);
        footer.addView(hairline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dip(1) / 4)));

        // 一行可以放一个或多个 logo（荣耀/华为共页），靠 FIT_CENTER 各自等比缩到框内
        logoRow = new LinearLayout(this);
        logoRow.setOrientation(LinearLayout.HORIZONTAL);
        logoRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dip(10);
        rlp.bottomMargin = dip(12);
        logoRow.setLayoutParams(rlp);
        footer.addView(logoRow);
        root.addView(footer);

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

        if (footer != null) {
            int[] ids = (idx >= 0 && idx < LOGO.length) ? LOGO[idx] : new int[0];
            footer.setVisibility(ids.length > 0 ? View.VISIBLE : View.GONE);
            logoRow.removeAllViews();
            // 单标给大框，多标并排时各占一半，保证两张都看得清又不挤
            boolean multi = ids.length > 1;
            int boxW = dip(multi ? 146 : 160);
            int boxH = dip(multi ? 26 : 34);
            for (int i = 0; i < ids.length; i++) {
                ImageView img = new ImageView(this);
                img.setScaleType(ImageView.ScaleType.FIT_CENTER);
                img.setImageResource(ids[i]);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(boxW, boxH);
                if (multi) {
                    lp.leftMargin = dip(6);
                    lp.rightMargin = dip(6);
                }
                img.setLayoutParams(lp);
                logoRow.addView(img);
            }
        }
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
