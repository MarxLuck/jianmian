package com.marx.wxcall;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

/**
 * 澎湃/小米 的「桌面快捷方式」不在默认权限页里，藏在 权限管理 → 其他权限 里。
 * 这里按 MIUI 的几套入口依次尝试直接跳过去，都不行就退到「应用信息」。
 */
public class MiuiPerm {

    /** @return 真的跳到了哪个页面，用于提示文案 */
    public static String openShortcutPermission(Activity a) {
        // ① 应用权限编辑页（MIUI 8~13 常用）
        String[][] comps = {
                {"com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorMainActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.MainAcitvity"},
        };
        for (String[] c : comps) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(c[0], c[1]));
                i.putExtra("extra_pkgname", a.getPackageName());
                i.putExtra("packageName", a.getPackageName());
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                a.startActivity(i);
                return "已打开该应用的权限页，点「其他权限」→ 桌面快捷方式 → 允许";
            } catch (Throwable ignored) {
            }
        }
        // ② MIUI 广播式入口
        try {
            Intent i = new Intent("miui.intent.action.APP_PERM_EDITOR");
            i.putExtra("extra_pkgname", a.getPackageName());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "已打开该应用的权限页，点「其他权限」→ 桌面快捷方式 → 允许";
        } catch (Throwable ignored) {
        }
        // ③ 安全中心首页
        try {
            Intent i = new Intent();
            i.setComponent(new ComponentName("com.miui.securitycenter",
                    "com.miui.securitycenter.MainActivity"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "已打开安全中心，走 应用管理 → 权限 → 见一面 → 其他权限 → 桌面快捷方式";
        } catch (Throwable ignored) {
        }
        // ④ 兜底：应用信息页
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + a.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "已打开应用信息，点「权限管理」→「其他权限」→ 桌面快捷方式";
        } catch (Throwable t) {
            return "打不开权限页，请手动到 设置→应用→见一面→权限管理→其他权限→桌面快捷方式";
        }
    }

    /**
     * 直接跳到这个应用的「权限管理」页。
     * 「受限设置」是 Android 13+ 对侧载 APK 的通用限制，不是小米独有；小米把解除入口
     * 放在权限管理页右上角「⋮」，叫「允许应用获取权限」，其他品牌叫「允许受限制的设置」。
     * 不解除的话，无障碍开关会显示「由受限设置控制」且点不动。
     */
    public static String openAppPermissionEditor(Activity a) {
        String[][] comps = {
                {"com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorMainActivity"},
        };
        for (String[] c : comps) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(c[0], c[1]));
                i.putExtra("extra_pkgname", a.getPackageName());
                i.putExtra("packageName", a.getPackageName());
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                a.startActivity(i);
                return "点右上角「⋮」→ 允许应用获取权限";
            } catch (Throwable ignored) {
            }
        }
        try {
            Intent i = new Intent("miui.intent.action.APP_PERM_EDITOR");
            i.putExtra("extra_pkgname", a.getPackageName());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "点右上角「⋮」→ 允许应用获取权限";
        } catch (Throwable ignored) {
        }
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + a.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "点「权限管理」→ 右上角「⋮」→ 允许应用获取权限";
        } catch (Throwable t) {
            return "手动走：设置→应用设置→见一面→权限管理→右上角「⋮」→允许应用获取权限";
        }
    }

    /** 本应用的「应用信息」页：能从这儿进权限、权限管理、其他权限，比在设置里翻三层快 */
    public static String openAppDetails(Activity a) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + a.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "已打开本应用的信息页，从这里进「权限」或「权限管理」";
        } catch (Throwable t) {
            return "打不开应用信息页，手动走：设置→应用→见一面";
        }
    }

    /**
     * 无障碍：先试「直接跳到本应用的无障碍开关页」，澎湃多数版本会忽略参数、退回列表页，所以一路兜底。
     */
    public static String openAccessibilityDetail(Activity a) {
        try {
            Intent i = new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS");
            i.putExtra("android.provider.extra.ACCESSIBILITY_SERVICE_COMPONENT_NAME",
                    a.getPackageName() + "/" + AutoService.class.getName());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "已尝试直达本应用的无障碍页；没直达就在无障碍列表里点「见一面」";
        } catch (Throwable ignored) {
        }
        try {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return "在「无障碍」列表里点「见一面」→ 打开";
        } catch (Throwable t) {
            return "打不开无障碍设置，手动走：设置里搜「无障碍」→ 见一面";
        }
    }

    /** 是否可能在 MIUI 上（只用来决定提示文案，不做功能判断） */
    public static boolean isMiui() {
        String p = android.os.Build.MANUFACTURER == null ? "" : android.os.Build.MANUFACTURER.toLowerCase();
        return p.contains("xiaomi") || p.contains("redmi") || p.contains("poco");
    }

    public static void noop(Context c) {
    }
}
