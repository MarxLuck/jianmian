package com.marx.wxcall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/** 接收「图标已固定到桌面」的系统回调，明确告诉用户成功，而不是让他去猜。 */
public class PinReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        final String target = intent == null ? "" : intent.getStringExtra("target");
        final Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(app,
                        "「" + (target == null ? "" : target) + "」已经放到桌面了 ✓ 回桌面就能看到",
                        Toast.LENGTH_LONG).show();
            }
        });
        AutoService.log("系统回调：图标已固定到桌面（" + target + "）");
    }
}
