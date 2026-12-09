package com.marx.wxcall;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;

import java.util.List;

/** 生成「带自定义人像的桌面图标」，点一下就进 CallActivity。 */
public class ShortcutHelper {

    public static final int ICON_SIZE = 288;

    public static String idOf(String target) {
        return "wx_" + Math.abs(target.hashCode());
    }

    /** 桌面上是不是已经固定过这个图标了 */
    public static boolean isPinned(Context ctx, String target) {
        try {
            ShortcutManager sm = (ShortcutManager) ctx.getSystemService(Context.SHORTCUT_SERVICE);
            if (sm == null) return false;
            List<ShortcutInfo> pinned = sm.getPinnedShortcuts();
            String id = idOf(target);
            for (ShortcutInfo s : pinned) {
                if (id.equals(s.getId())) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * @param ctx   上下文
     * @param e     联系人配置
     * @param label 桌面显示的名字
     * @return REQUESTING=已下发给系统（会弹确认框）；PINNED=本来就在桌面；FAIL=不支持或失败
     */
    public static final int REQUESTING = 1;
    public static final int PINNED = 2;
    public static final int FAIL = 0;

    public static int create(Context ctx, Prefs.Entry e, String label) {
        ShortcutManager sm = (ShortcutManager) ctx.getSystemService(Context.SHORTCUT_SERVICE);
        if (sm == null) return FAIL;
        if (!sm.isRequestPinShortcutSupported()) return FAIL;
        if (isPinned(ctx, e.target)) return PINNED;

        Bitmap bmp = ImgUtil.load(e.photo, ICON_SIZE);
        if (bmp == null) return FAIL;

        Intent i = new Intent(ctx, CallActivity.class);
        i.setAction(Intent.ACTION_VIEW);
        i.putExtra("target", e.target);

        String id = idOf(e.target);
        ShortcutInfo si = new ShortcutInfo.Builder(ctx, id)
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(Icon.createWithBitmap(bmp))
                .setIntent(i)
                .build();

        try {
            Intent cbIntent = new Intent(ctx, PinReceiver.class);
            cbIntent.setAction("com.marx.wxcall.PIN_RESULT");
            cbIntent.putExtra("target", e.target);
            PendingIntent cb = PendingIntent.getBroadcast(ctx, id.hashCode(), cbIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            boolean ok = sm.requestPinShortcut(si, cb.getIntentSender());
            try {
                sm.pushDynamicShortcut(si);
            } catch (Throwable ignored) {
            }
            return ok ? REQUESTING : FAIL;
        } catch (Throwable t) {
            return FAIL;
        }
    }

    public static boolean pinSupported(Context ctx) {
        ShortcutManager sm = (ShortcutManager) ctx.getSystemService(Context.SHORTCUT_SERVICE);
        return sm != null && sm.isRequestPinShortcutSupported();
    }
}
