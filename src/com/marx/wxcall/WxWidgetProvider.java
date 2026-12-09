package com.marx.wxcall;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.widget.RemoteViews;
import android.widget.Toast;

import java.io.File;
import java.util.List;

/**
 * 桌面小组件：一块大方块，上面是照片、下面一行名字，点一下就拨视频。
 * 点它只发一个广播 → 直接交给无障碍服务开跑，不经过 Activity，所以不需要「后台弹出界面」权限。
 *
 * 支持多块：每块小组件按自己的 widgetId 记住「我是给谁的」（映射存在 Prefs 的 widget_map 里），
 * 新建那一刻由 config 页写下的 widget_pending 决定它绑定到谁。
 */
public class WxWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_CALL = "com.marx.wxcall.WIDGET_CALL";
    public static final String ACTION_REFRESH = "com.marx.wxcall.WIDGET_REFRESH";

    /** 照片边长：太大 RemoteViews 传不过去（约 1MB 上限） */
    private static final int PHOTO_SIZE = 384;

    private static final String MAP = "widget_map";       // "id|名字;id|名字;"
    private static final String PENDING = "widget_pending"; // 下一个新小组件绑给谁

    public static ComponentName comp(Context c) {
        return new ComponentName(c, WxWidgetProvider.class);
    }

    // ---------------- widgetId → 联系人 ----------------

    private static String mapGet(Context c, int id) {
        String raw = Prefs.getStr(c, MAP);
        if (raw.length() == 0) return "";
        for (String seg : raw.split(";")) {
            int p = seg.indexOf('|');
            if (p <= 0) continue;
            try {
                if (Integer.parseInt(seg.substring(0, p)) == id) return seg.substring(p + 1);
            } catch (Throwable ignored) {
            }
        }
        return "";
    }

    private static void mapPut(Context c, int id, String target) {
        String raw = Prefs.getStr(c, MAP);
        StringBuilder sb = new StringBuilder();
        boolean exists = false;
        if (raw.length() > 0) {
            for (String seg : raw.split(";")) {
                int p = seg.indexOf('|');
                if (p <= 0) continue;
                int sid = -1;
                try {
                    sid = Integer.parseInt(seg.substring(0, p));
                } catch (Throwable ignored) {
                }
                if (sid < 0) continue;
                if (sid == id) {
                    sb.append(id).append('|').append(target).append(';');
                    exists = true;
                } else {
                    sb.append(seg).append(';');
                }
            }
        }
        if (!exists) sb.append(id).append('|').append(target).append(';');
        Prefs.setStr(c, MAP, sb.toString());
    }

    private static void mapRemove(Context c, int id) {
        String raw = Prefs.getStr(c, MAP);
        if (raw.length() == 0) return;
        StringBuilder sb = new StringBuilder();
        for (String seg : raw.split(";")) {
            int p = seg.indexOf('|');
            if (p <= 0) continue;
            int sid = -1;
            try {
                sid = Integer.parseInt(seg.substring(0, p));
            } catch (Throwable ignored) {
            }
            if (sid != id) sb.append(seg).append(';');
        }
        Prefs.setStr(c, MAP, sb.toString());
    }

    /** 这块组件归谁：自己的映射 → 还没认领的 pending → 最近一个人 */
    private static String targetOf(Context c, int id) {
        String t = mapGet(c, id);
        if (t.length() > 0) return t;
        String pend = Prefs.getStr(c, PENDING);
        if (pend.length() > 0 && Prefs.get(c, pend) != null) {
            mapPut(c, id, pend);
            Prefs.setStr(c, PENDING, "");
            return pend;
        }
        String last = Prefs.getStr(c, "last_target");
        if (last.length() > 0 && Prefs.get(c, last) != null) {
            mapPut(c, id, last);
            return last;
        }
        List<Prefs.Entry> all = Prefs.all(c);
        if (!all.isEmpty()) {
            String n = all.get(all.size() - 1).target;
            mapPut(c, id, n);
            return n;
        }
        return "";
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
        for (int id : ids) {
            try {
                m.updateAppWidget(id, build(ctx, id));
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onDeleted(Context ctx, int[] ids) {
        for (int id : ids) mapRemove(ctx, id);
        super.onDeleted(ctx, ids);
    }

    @Override
    public void onReceive(Context ctx, Intent it) {
        super.onReceive(ctx, it);
        String a = it == null || it.getAction() == null ? "" : it.getAction();
        if (ACTION_REFRESH.equals(a)) {
            AppWidgetManager m = AppWidgetManager.getInstance(ctx);
            onUpdate(ctx, m, m.getAppWidgetIds(comp(ctx)));
            return;
        }
        if (ACTION_CALL.equals(a)) {
            String t = it.getStringExtra("target");
            Prefs.Entry e = Prefs.get(ctx, t);
            if (e == null) e = Prefs.get(ctx, Prefs.getStr(ctx, "last_target"));
            if (e == null || e.target.length() == 0) {
                toast(ctx, "还没配置联系人，先打开「见一面」");
                return;
            }
            if (Prefs.getScript(ctx, e.target).length() == 0) {
                toast(ctx, "「" + e.target + "」还没示教过，先打开「见一面」录一遍");
                return;
            }
            if (AutoService.instance != null) {
                AutoService.instance.startFlow(e.target, e.speaker);
            } else {
                toast(ctx, "无障碍没开，只把微信打开了");
                try {
                    Intent i = new Intent();
                    i.setComponent(new ComponentName("com.tencent.mm", "com.tencent.mm.ui.LauncherUI"));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** 配置页改完照片/名字后叫它刷一下 */
    public static void refresh(Context c) {
        try {
            Intent i = new Intent(c, WxWidgetProvider.class);
            i.setAction(ACTION_REFRESH);
            c.sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    public static RemoteViews build(Context ctx, int widgetId) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_call);

        String target = targetOf(ctx, widgetId);
        Prefs.Entry e = Prefs.get(ctx, target);
        String photo = e == null ? "" : e.photo;

        rv.setTextViewText(R.id.widget_name, target.length() == 0 ? "点一下打视频" : target);

        Bitmap bmp = null;
        if (photo.length() > 0 && new File(photo).exists()) bmp = ImgUtil.load(photo, PHOTO_SIZE);
        if (bmp != null) rv.setImageViewBitmap(R.id.widget_photo, bmp);
        else rv.setImageViewResource(R.id.widget_photo, R.mipmap.ic_launcher);

        Intent i = new Intent(ctx, WxWidgetProvider.class);
        i.setAction(ACTION_CALL);
        i.putExtra("target", target);
        i.setData(Uri.parse("wxcall://widget/" + widgetId));
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 2000 + widgetId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        rv.setOnClickPendingIntent(R.id.widget_photo, pi);
        rv.setOnClickPendingIntent(R.id.widget_name, pi);
        return rv;
    }

    private static void toast(Context c, String s) {
        try {
            Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
    }
}
