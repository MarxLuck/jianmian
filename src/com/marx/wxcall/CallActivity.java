package com.marx.wxcall;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.Toast;

/** 桌面图标点进来后走的「跳板」：检查无障碍，然后把活交给 AutoService，自己立刻退出。 */
public class CallActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String target = getIntent() == null ? null : getIntent().getStringExtra("target");
        Prefs.Entry e = Prefs.get(this, target);
        if (e == null) e = new Prefs.Entry(target == null ? "" : target, "", false);

        if (e.target.length() == 0) {
            toast("没有配置联系人");
            finish();
            return;
        }

        if (!isAutoOn()) {
            askEnable();
            return;
        }

        if (!AutoService.isConnected()) {
            AutoService.log("无障碍服务未连接，尝试直接拉起微信");
            openWeChat();
            toast("无障碍服务没就绪，只打开了微信");
            finish();
            return;
        }

        if (Prefs.getScript(this, e.target).length() == 0) {
            toast("还没示教过：先打开「见一面」，点「④ 示教一遍」");
            try {
                startActivity(new Intent(this, ConfigActivity.class));
            } catch (Throwable ignored) {
            }
            finish();
            return;
        }

        AutoService.instance.startFlow(e.target, e.speaker);
        finish();
    }

    private void askEnable() {
        new AlertDialog.Builder(this)
                .setTitle("还差一步")
                .setMessage("需要先打开「见一面」的无障碍服务，点一下图标才能真正自动拨视频。\n\n（这是安卓系统的安全限制，只能手动开一次，之后不用再管。）")
                .setPositiveButton("去开启", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        try {
                            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                        } catch (Throwable t) {
                            toast("打不开无障碍设置");
                        }
                        finish();
                    }
                })
                .setNegativeButton("只打开微信", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        openWeChat();
                        finish();
                    }
                })
                .setCancelable(false)
                .show();
    }

    private void openWeChat() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage("com.tencent.mm");
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 与 ConfigActivity 同一套精确比对，避免两处判断不一致 */
    private boolean isAutoOn() {
        try {
            String s = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (s == null || s.length() == 0) return false;
            android.content.ComponentName cn = new android.content.ComponentName(
                    getPackageName(), AutoService.class.getName());
            String full = cn.flattenToString(), shorty = cn.flattenToShortString();
            for (String part : s.split(":")) {
                String p = part.trim();
                if (p.length() == 0) continue;
                if (p.equals(full) || p.equals(shorty)) return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private void toast(String s) {
        try {
            Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }
}
