package com.marx.wxcall;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.graphics.PixelFormat;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;

/**
 * 无障碍自动化：微信 → 搜索 → 点联系人 → 聊天页「+」→「视频通话」→「视频通话」→（可选）免提。
 * 每一步都有超时保护；失败即停，不做任何破坏性操作。结束时把日志放进剪贴板。
 */
public class AutoService extends AccessibilityService {

    private static final String WX = "com.tencent.mm";

    private static final int S_WAIT_WX = 1;
    private static final int S_SEARCH = 2;
    private static final int S_INPUT = 3;
    private static final int S_RESULT = 4;
    private static final int S_MORE = 5;
    private static final int S_MENU = 6;
    private static final int S_DIALOG = 7;
    private static final int S_SPEAKER = 8;
    private static final int S_DONE = 9;
    private static final int S_REPLAY = 10;
    private static final int S_UNMUTE = 11;   // 通话页：安全尝试点掉「静音」

    public static volatile AutoService instance;
    public static volatile String lastPkg = "";
    public static volatile String lastStepName = "";

    private static final LinkedList<String> LOGS = new LinkedList<String>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile boolean running = false;
    private int step = 0;
    private long stepAt = 0;
    private int backCount = 0;
    private int tapTry = 0;
    private int nullRoot = 0;
    private boolean barTried = false;
    private boolean iconTried = false;
    private boolean probed = false;
    private String lastProbe = "";

    // 示教：点几下就是几步，不预设模板；输入法那种要连点几下才算一件事的，点「组」收进同一步
    private WindowManager wm;
    private View teachLayer;      // 全屏透明层：接住手点、记下来、再把这一下补发给微信
    private View teachBar;        // 左上角小框：唯一看得见的窗口，它占多大就是多大
    private TextView teachTip;
    private TextView teachCombine;
    private WindowManager.LayoutParams barParams;
    private volatile boolean teaching = false;
    private volatile boolean touchable = true;
    private boolean combining = false;                                  // 组合中：接下来的点都算同一步
    private final List<List<int[]>> taught = new ArrayList<List<int[]>>();  // 每步 = 若干 {x, y, 与上一下的间隔}
    private long downAt = 0;
    private float downX = 0, downY = 0;
    private long lastInjectAt = 0, lastTapAt = 0;
    private int lastInjectX = 0, lastInjectY = 0, echoRetry = 0;
    private List<List<int[]>> playSteps = new ArrayList<List<int[]>>();
    private int playIdx = 0;
    private int playPt = 0;
    private boolean dumped = false;
    private long unmuteAt = 0L;
    private boolean unmuteDone = false;
    private String target = "";
    private boolean wantSpeaker = false;
    private long lastFillTry = 0;

    // ---------------- 日志 ----------------

    public static synchronized void log(String s) {
        String t = new SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new Date()) + "  " + s;
        LOGS.addLast(t);
        while (LOGS.size() > 400) LOGS.removeFirst();
    }

    /**
     * 把连接/断开事件写进 SharedPreferences，进程被杀也不丢。
     * 用于排查「无障碍莫名其妙掉了」：能看到掉的时间点，以及是不是刚覆盖安装过。
     */
    public static synchronized void record(Context c, String what) {
        try {
            SharedPreferences sp = c.getSharedPreferences("acc_diag", Context.MODE_PRIVATE);
            String old = sp.getString("events", "");
            String ts = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(new Date());
            String line = ts + "  " + what;
            String all = old.length() == 0 ? line : old + "\n" + line;
            // 只留最近 30 条
            String[] arr = all.split("\n");
            if (arr.length > 30) {
                StringBuilder sb = new StringBuilder();
                for (int i = arr.length - 30; i < arr.length; i++) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(arr[i]);
                }
                all = sb.toString();
            }
            sp.edit().putString("events", all).apply();
        } catch (Throwable ignored) {}
    }

    public static String diagText(Context c) {
        try {
            SharedPreferences sp = c.getSharedPreferences("acc_diag", Context.MODE_PRIVATE);
            String s = sp.getString("events", "");
            return s.length() == 0 ? "（还没有连接记录）" : s;
        } catch (Throwable t) { return "读取失败"; }
    }

    public static synchronized String logText() {
        StringBuilder sb = new StringBuilder();
        for (String s : LOGS) sb.append(s).append('\n');
        return sb.length() == 0 ? "（还没有日志，说明流程根本没跑到无障碍服务里）" : sb.toString();
    }

    public static synchronized String logTail(int n) {
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, LOGS.size() - n);
        for (int i = start; i < LOGS.size(); i++) sb.append(LOGS.get(i)).append('\n');
        return sb.toString();
    }

    public static synchronized void clearLog() {
        LOGS.clear();
    }

    public static boolean isConnected() {
        return instance != null;
    }

    // ---------------- 生命周期 ----------------

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        log("无障碍服务已连接");
        record(this, "已连接");
        // 用户刚在系统设置里把无障碍打开：直接把配置页拉回来，省得一层层按返回
        try {
            PackageManager pm = getPackageManager();
            long updateAt = pm.getPackageInfo(getPackageName(), 0).lastUpdateTime;
            long prev = getSharedPreferences("acc_diag", Context.MODE_PRIVATE)
                    .getLong("last_update", 0L);
            if (prev != 0L && prev != updateAt) {
                record(this, "检测到覆盖安装 → 系统通常会把无障碍开关作废，需重开一次");
            }
            getSharedPreferences("acc_diag", Context.MODE_PRIVATE)
                    .edit().putLong("last_update", updateAt).apply();
        } catch (Throwable ignored) {}

        try {
            if (Prefs.flag(this, "waiting_acc")) {
                Prefs.setFlag(this, "waiting_acc", false);
                Intent i = new Intent(this, ConfigActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(i);
                log("无障碍已开，自动跳回配置页");
            }
        } catch (Throwable t) {
            log("自动跳回配置页失败：" + t.getMessage());
        }
    }

    @Override
    public void onDestroy() {
        instance = null;
        running = false;
        log("无障碍服务被系统断开");
        record(this, "断开（系统回收/关闭开关/覆盖安装）");
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!running) return;
        try {
            tick();
        } catch (Throwable ignored) {
        }
    }

    // ---------------- 入口 ----------------

    public void startFlow(String who, boolean speaker) {
        if (who == null || who.trim().length() == 0) {
            log("没有配置联系人，忽略");
            return;
        }
        target = who.trim();
        wantSpeaker = speaker;
        backCount = 0;
        tapTry = 0;
        nullRoot = 0;
        barTried = false;
        iconTried = false;
        probed = false;
        lastProbe = "";
        dumped = false;
        unmuteDone = false;
        unmuteAt = 0L;
        stepAt = System.currentTimeMillis();

        // 有示教脚本就一直照脚本点，不再依赖读微信的界面（这台机读不到）
        List<List<int[]>> sc = parseSteps(Prefs.getScript(this, target));
        if (!sc.isEmpty()) {
            playSteps = sc;
            playIdx = 0;
            playPt = 0;
            step = S_REPLAY;
            running = true;
            log("=== 开始（回放 " + sc.size() + " 步）：" + target + (speaker ? "（自动免提）" : ""));
            putClip(target);
            maxVolume();
            forceUnmute();
            launchWeChatHome(Prefs.cleanHome(this));
            handler.removeCallbacks(ticker);
            handler.postDelayed(ticker, 1000);
            return;
        }

        step = S_WAIT_WX;
        running = true;
        log("=== 开始：" + target + (speaker ? "（自动免提）" : ""));
        log("提示：还没有示教脚本，先按界面上的逻辑找搜索入口");

        launchWeChatHome(Prefs.cleanHome(this));

        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 1000);
    }

    // ---------------- 示教：录一遍点哪里 ----------------

    /** 进入示教：不预设步骤，点几下就记几步；输入法那种要连点几下的，点亮「组」收进同一步 */
    public void startTeach(String who) {
        if (who == null || who.trim().length() == 0) {
            log("示教：没有联系人名字");
            return;
        }
        target = who.trim();
        running = false;
        teaching = true;
        combining = false;
        taught.clear();
        playIdx = 0;
        playPt = 0;
        log("=== 示教开始（" + target + "）：点几下记几步，没有固定步数");
        putClip(target);
        showTeach();
        // 先把微信清回首页，保证每次都从同一个起点开始点
        launchWeChatHome(Prefs.cleanHome(this));
    }

    /** 全屏透明层接住手点 + 左上角一个小框做按钮；小框占多大就是多大，不多挡一个像素 */
    private void showTeach() {
        try {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            if (wm == null) {
                log("示教：拿不到窗口服务");
                return;
            }
            if (teachLayer == null) {
                teachLayer = new View(this);
                teachLayer.setBackgroundColor(0x01000000);
                teachLayer.setOnTouchListener(teachTouch);
            }
            touchable = true;
            wm.addView(teachLayer, layerParams(true));

            if (teachBar == null) teachBar = buildBar();
            updateTip();
            barParams = new WindowManager.LayoutParams();
            barParams.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
            barParams.format = PixelFormat.TRANSLUCENT;
            barParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            barParams.width = WindowManager.LayoutParams.WRAP_CONTENT;
            barParams.height = WindowManager.LayoutParams.WRAP_CONTENT;
            barParams.gravity = Gravity.TOP | Gravity.START;
            barParams.x = 8;
            barParams.y = (int) (getResources().getDisplayMetrics().heightPixels * 0.115f);
            barParams.setTitle("wxcall-bar");
            wm.addView(teachBar, barParams);
        } catch (Throwable t) {
            log("示教层添加失败：" + t);
        }
    }

    /** 小框：上面一行是进度，下面一行是 ☰ 拖动 / ↺ 撤销 / 组 / 结束 */
    private View buildBar() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(0xE6151A22);
        bar.setPadding(6, 6, 6, 6);

        teachTip = new TextView(this);
        teachTip.setTextSize(11);
        teachTip.setTextColor(0xFFFFFFFF);
        teachTip.setMaxLines(3);
        teachTip.setMaxWidth((int) (132 * d));
        bar.addView(teachTip);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        // 「☰」是把手：按住整条可以拖到不挡事的地方；拖动不经过录制层，绝不会被记成点击
        final TextView grip = new TextView(this);
        grip.setText("☰");
        grip.setTextSize(14);
        grip.setTextColor(0xFF8AB4F8);
        grip.setPadding(8, 8, 8, 8);
        grip.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy;
            int sx, sy;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (barParams == null) return true;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = e.getRawX();
                        dy = e.getRawY();
                        sx = barParams.x;
                        sy = barParams.y;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        barParams.x = sx + (int) (e.getRawX() - dx);
                        barParams.y = sy + (int) (e.getRawY() - dy);
                        try {
                            wm.updateViewLayout(teachBar, barParams);
                        } catch (Throwable ignored) {
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
        row.addView(grip);

        TextView undo = new TextView(this);
        undo.setText("↺");
        undo.setTextSize(15);
        undo.setTextColor(0xFFFFC107);
        undo.setPadding(8, 8, 8, 8);
        undo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                undoStep();
            }
        });
        row.addView(undo);

        teachCombine = new TextView(this);
        teachCombine.setText("组");
        teachCombine.setTextSize(12);
        teachCombine.setTextColor(0xFFFFFFFF);
        teachCombine.setPadding(8, 8, 8, 8);
        teachCombine.setBackgroundColor(0x4448A0FF);
        teachCombine.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleCombine();
            }
        });
        row.addView(teachCombine);

        TextView stop = new TextView(this);
        stop.setText("结束");
        stop.setTextSize(12);
        stop.setTextColor(0xFFFFFFFF);
        stop.setBackgroundColor(0xCCD32F2F);
        stop.setPadding(8, 8, 8, 8);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopTeach();
            }
        });
        row.addView(stop);
        bar.addView(row);
        return bar;
    }

    /** 全屏层上的手点：按下记时间，抬起判一次点击（滑动、连点都过滤掉） */
    private final View.OnTouchListener teachTouch = new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downAt = System.currentTimeMillis();
                    downX = e.getRawX();
                    downY = e.getRawY();
                    return true;
                case MotionEvent.ACTION_UP:
                    onTaughtTap((int) e.getRawX(), (int) e.getRawY(),
                            System.currentTimeMillis() - downAt,
                            Math.abs(e.getRawX() - downX), Math.abs(e.getRawY() - downY));
                    return true;
                default:
                    return true;
            }
        }
    };

    private void updateTip() {
        if (teachTip == null) return;
        int n = taught.size();
        int pts = 0;
        for (List<int[]> g : taught) pts += g.size();
        String s = "已记 " + n + " 步" + (pts > n ? "（共 " + pts + " 下）" : "");
        if (combining) s = "组合中：接下来的点算同一步\n" + s;
        teachTip.setText(s);
        if (teachCombine != null) {
            teachCombine.setText(combining ? "组 · 已开" : "组");
            teachCombine.setBackgroundColor(combining ? 0xCC2E7D32 : 0x4448A0FF);
        }
    }

    /** 撤销：组合中只去掉最后一下，否则整步撤掉 */
    private void undoStep() {
        if (!teaching) return;
        if (taught.isEmpty()) {
            log("示教：还没有记到东西");
            return;
        }
        List<int[]> last = taught.get(taught.size() - 1);
        if (combining && last.size() > 1) {
            last.remove(last.size() - 1);
            log("示教：这一步去掉最后一下，还剩 " + last.size() + " 下");
        } else {
            taught.remove(taught.size() - 1);
            log("示教：撤掉最后一步，现在 " + taught.size() + " 步");
        }
        updateTip();
    }

    private void toggleCombine() {
        if (!teaching) return;
        combining = !combining;
        log(combining ? "示教：组合开着，接下来的点都算同一步" : "示教：组合关了，一点一步");
        updateTip();
    }

    /** 收到一下真实触摸：先记下来，再把这一下补发给微信（不补发微信不动，你就不知道下一步点哪） */
    private void onTaughtTap(int x, int y, long dur, float dx, float dy) {
        if (!teaching) return;
        if (dx > 20 || dy > 20) {
            log("示教：滑动忽略 " + x + "," + y);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastInjectAt < 260) {
            boolean echo = Math.abs(x - lastInjectX) < 14 && Math.abs(y - lastInjectY) < 14;
            if (echo && echoRetry < 2) {
                echoRetry++;
                log("示教：这一下被自己接住了，补发一次 " + x + "," + y);
                forwardTap(x, y);
                return;
            }
            log("示教：挨得太近，当手抖忽略 " + x + "," + y);
            return;
        }
        echoRetry = 0;
        if (combining && !taught.isEmpty()) {
            List<int[]> g = taught.get(taught.size() - 1);
            int gap = (int) Math.min(700, Math.max(120, lastTapAt == 0 ? 200 : now - lastTapAt));
            g.add(new int[]{x, y, gap});
            log("示教：第 " + taught.size() + " 步再加一下 → " + x + "," + y + "（这步现在 " + g.size() + " 下）");
        } else {
            List<int[]> g = new ArrayList<int[]>();
            g.add(new int[]{x, y, 0});
            taught.add(g);
            log("示教 第 " + taught.size() + " 步 → " + x + "," + y);
        }
        lastTapAt = now;
        updateTip();
        forwardTap(x, y);
    }

    /**
     * 关键改动：层不再拆掉重加，只把它临时改成「可穿透」，把这一下补发给系统。
     * 补发只走三四十毫秒，所以不会出现「点两三次才响应」；层一直在，也不会漏记。
     */
    private void forwardTap(final int x, final int y) {
        lastInjectAt = System.currentTimeMillis();
        lastInjectX = x;
        lastInjectY = y;
        setLayerTouchable(false);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                tap(x, y);
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (teaching) setLayerTouchable(true);
                    }
                }, 130);
            }
        }, 40);
    }

    private void setLayerTouchable(boolean t) {
        if (teachLayer == null || wm == null) return;
        if (touchable == t) return;
        touchable = t;
        try {
            wm.updateViewLayout(teachLayer, layerParams(t));
        } catch (Throwable ignored) {
        }
    }

    private WindowManager.LayoutParams layerParams(boolean touch) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
        lp.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
        lp.format = PixelFormat.TRANSLUCENT;
        lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | (touch ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        lp.width = WindowManager.LayoutParams.MATCH_PARENT;
        lp.height = WindowManager.LayoutParams.MATCH_PARENT;
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.setTitle("wxcall-teach");
        return lp;
    }

    public void stopTeach() {
        if (!teaching) return;
        teaching = false;
        try {
            if (teachLayer != null && wm != null) wm.removeView(teachLayer);
        } catch (Throwable ignored) {
        }
        try {
            if (teachBar != null && wm != null) wm.removeView(teachBar);
        } catch (Throwable ignored) {
        }
        touchable = true;
        int pts = 0;
        for (List<int[]> g : taught) pts += g.size();
        Prefs.putScript(this, target, encodeSteps(taught));
        log("=== 示教结束：录到 " + taught.size() + " 步（共 " + pts + " 下），已存给「" + target + "」");
        toastOnUi("已录好 " + taught.size() + " 步" + (pts > taught.size() ? "（" + pts + " 下）" : ""));

        // 存完把配置页拉回前台，并带上结果：那边会弹一张「已保存」卡，可以直接开下一次
        try {
            Intent i = new Intent(this, ConfigActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            i.putExtra(ConfigActivity.EXTRA_SAVED_STEPS, taught.size());
            i.putExtra(ConfigActivity.EXTRA_SAVED_PTS, pts);
            i.putExtra(ConfigActivity.EXTRA_SAVED_WHO, target);
            startActivity(i);
            log("示教已保存，配置页已拉回前台");
        } catch (Throwable t) {
            log("保存后拉回配置页失败：" + t.getMessage());
        }
    }

    private String encodeSteps(List<List<int[]>> steps) {
        StringBuilder sb = new StringBuilder();
        for (List<int[]> g : steps) {
            if (sb.length() > 0) sb.append(';');
            for (int i = 0; i < g.size(); i++) {
                if (i > 0) sb.append('|');
                int[] p = g.get(i);
                sb.append(p[0]).append(',').append(p[1]).append(',').append(p[2]);
            }
        }
        return sb.toString();
    }

    private List<List<int[]>> parseSteps(String raw) {
        List<List<int[]>> out = new ArrayList<List<int[]>>();
        if (raw == null || raw.length() == 0) return out;
        for (String seg : raw.split(";")) {
            if (seg.length() == 0) continue;
            List<int[]> g = new ArrayList<int[]>();
            for (String pt : seg.split("\\|")) {
                String[] p = pt.split(",");
                if (p.length < 2) continue;
                try {
                    int gap = p.length > 2 ? Integer.parseInt(p[2].trim()) : 0;
                    g.add(new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), gap});
                } catch (Throwable ignored) {
                }
            }
            if (!g.isEmpty()) out.add(g);
        }
        return out;
    }

    /** 把名字放进剪贴板：示教/回放时，搜索框里长按就能直接「粘贴」 */
    private void putClip(String s) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("wxcall", s));
                log("已把「" + s + "」放进剪贴板，搜索框长按可直接粘贴");
            }
        } catch (Throwable t) {
            log("写剪贴板失败：" + t);
        }
    }

    /**
     * 回放时把名字直接写进微信搜索框（兜底，不依赖剪贴板）。
     * 回放原本靠坐标长按→粘贴，但跳到微信那一下剪贴板可能被系统清掉，名字就没进搜索框。
     * 检测到搜索页顶部的输入框且内容不是目标名字时，用无障碍 SET_TEXT 直接写入。
     * 只在屏幕上半部的输入框动手，绝不碰聊天页底部的发消息框。
     */
    private void fillSearchBox(AccessibilityNodeInfo root) {
        if (root == null || target.length() == 0) return;
        // 节流：1.2 秒内只尝试一次，避免每帧都动搜索框、干扰坐标回放
        long now = System.currentTimeMillis();
        if (now - lastFillTry < 1200) return;
        int h = getResources().getDisplayMetrics().heightPixels;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 800) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            String cls = n.getClassName() == null ? "" : n.getClassName().toString();
            if (cls.contains("EditText")) {
                Rect r = new Rect();
                try { n.getBoundsInScreen(r); } catch (Throwable t) { r.setEmpty(); }
                // 只处理屏幕上半部的输入框（微信搜索框在顶部），避免误伤聊天输入框
                if (!r.isEmpty() && r.top >= 0 && r.top < h * 0.45f) {
                    CharSequence cur = n.getText();
                    if (cur == null || !target.equals(cur.toString())) {
                        lastFillTry = now;
                        Bundle b = new Bundle();
                        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, target);
                        boolean ok;
                        try {
                            ok = n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
                        } catch (Throwable t) {
                            ok = false;
                        }
                        if (ok) {
                            log("回放兜底：已把「" + target + "」直接写进搜索框（不依赖剪贴板）");
                        } else {
                            // 写不进去就刷新剪贴板，让示教脚本自带的「长按→粘贴」兜底
                            putClip(target);
                        }
                    }
                    return;   // 找到顶部输入框就停，不往下翻
                }
            }
            int cnt = n.getChildCount();
            for (int i = 0; i < cnt; i++) {
                AccessibilityNodeInfo ch;
                try { ch = n.getChild(i); } catch (Throwable t) { ch = null; }
                if (ch != null) q.add(ch);
            }
        }
    }

    private void toastOnUi(final String s) {        handler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    Toast.makeText(AutoService.this, s, Toast.LENGTH_LONG).show();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public void stopFlow() {
        if (!running) return;
        finishFlow("已手动停止");
    }

    /**
     * 不依赖「获取应用列表」权限：直接点名 LauncherUI 这个界面。
     * 显式 Component 启动不受包可见性限制影响。
     * clear=true 时带上 CLEAR_TASK：把微信那个任务栈清空重开，等于「从主界面开始」。
     */
    private boolean launchWeChatHome(boolean clear) {
        try {
            Intent i = new Intent();
            i.setComponent(new ComponentName(WX, "com.tencent.mm.ui.LauncherUI"));
            int f = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED;
            if (clear) f |= Intent.FLAG_ACTIVITY_CLEAR_TASK;
            i.addFlags(f);
            startActivity(i);
            log(clear ? "清掉微信任务栈并重开（应回到微信主界面）" : "拉起微信（清栈关着）");
            return true;
        } catch (Throwable t) {
            log("显式拉起失败：" + t);
        }
        try {
            Intent j = getPackageManager().getLaunchIntentForPackage(WX);
            if (j != null) {
                j.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(j);
                log("拉起微信（普通方式，无法清栈）");
                return true;
            }
            log("找不到微信启动入口（可能被「获取应用列表」权限挡住）");
        } catch (Throwable t) {
            log("拉起微信失败：" + t);
        }
        return false;
    }

    /** 配置页的「强制回微信首页」自测按钮：通话中一下都不清，免得把正在打的视频掐断 */
    public String goWeChatHome() {
        if (isInCall()) {
            log("当前在通话，只把微信拉到前台，不清栈");
            launchWeChatHome(false);
            return "正在通话：已把微信拉到前台，没有清栈";
        }
        boolean ok = launchWeChatHome(true);
        return ok ? "已清栈重开微信，现在应该停在微信主界面" : "拉不起来，先看日志";
    }

    private boolean isInCall() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return false;
            int m = am.getMode();
            return m == android.media.AudioManager.MODE_IN_CALL
                    || m == android.media.AudioManager.MODE_IN_COMMUNICATION;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 回放节奏：0 稳 1 标准 2 快（默认标准） */
    private float speedFactor() {
        int s = Prefs.getInt(this, "speed", 1);
        if (s == 0) return 1.45f;
        if (s == 2) return 0.62f;
        return 1f;
    }

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            try {
                tick();
            } catch (Throwable t) {
                log("异常：" + t);
            }
            if (running) handler.postDelayed(this, 150);
        }
    };

    // ---------------- 状态机 ----------------

    private void tick() {
        if (!running) return;
        if (teaching) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            nullRoot++;
            if (nullRoot == 10) log("读不到屏幕内容（根节点为空），无障碍可能被系统限制");
            return;
        }
        nullRoot = 0;

        CharSequence cs = root.getPackageName();
        String pkg = cs == null ? "" : cs.toString();
        lastPkg = pkg;
        long now = System.currentTimeMillis();
        lastStepName = nameOf(step);

        // 系统权限弹窗（首次视频通话会要相机/麦克风）
        if (!pkg.equals(WX) && (pkg.contains("permission") || pkg.contains("packageinstaller"))) {
            AccessibilityNodeInfo ok = findText(root, true, "始终允许", "仅在使用中允许", "允许", "本次允许");
            if (ok != null && click(ok)) {
                log("点了系统授权");
                return;
            }
        }

        // 微信自家的更新/活动弹窗，挡住就点掉（只点这几个安全词）
        if (pkg.equals(WX) && step <= S_SEARCH) {
            AccessibilityNodeInfo close = findText(root, true, "以后再说", "暂不更新", "以后更新", "我知道了");
            if (close != null && click(close)) {
                log("关掉微信弹窗");
                return;
            }
        }

        switch (step) {

            case S_WAIT_WX: {
                if (pkg.equals(WX)) {
                    log("微信已在前台");
                    setStep(S_SEARCH, 900);
                } else if (now - stepAt > 15000) {
                    abort("微信没起来，当前前台是 " + pkg);
                }
                break;
            }

            case S_SEARCH: {
                if (!pkg.equals(WX)) {
                    if (now - stepAt > 9000) abort("当前不在微信（" + pkg + "）");
                    return;
                }
                // 0 自检：一次性把无障碍实际能读到什么打进日志（这行最关键）
                if (!probed) {
                    probed = true;
                    lastProbe = probe(root);
                    log("自检：" + lastProbe);
                }
                boolean blind = lastProbe != null && lastProbe.contains("文本=0");
                // ① 文字 / 描述 找搜索入口
                AccessibilityNodeInfo s = findText(root, true, "搜索");
                if (s == null) s = findDesc(root, "搜索", "Search");
                if (s != null && click(s)) {
                    log("打开搜索入口");
                    setStep(S_INPUT, 700);
                    return;
                }
                // ② 会话列表里如果就有这个人，直接点开，省掉搜索
                AccessibilityNodeInfo row = rowInList(root, target);
                if (row != null && click(row)) {
                    log("在会话列表直接点开：" + target);
                    setStep(S_MORE, 1500);
                    return;
                }
                // ③ 新版微信首页没有搜索条，只有标题栏右上角一个放大镜图标
                if (!iconTried) {
                    AccessibilityNodeInfo icon = topRightIcon(root);
                    if (icon != null) {
                        Rect ir = new Rect();
                        icon.getBoundsInScreen(ir);
                        log("找到右上角搜索图标 center=" + ir.centerX() + "," + ir.centerY());
                        iconTried = true;
                        if (click(icon)) {
                            setStep(S_INPUT, 900);
                            return;
                        }
                    }
                }
                // ③b 点不到图标 / 根本读不到节点，就按坐标点放大镜（标题栏右上，不会碰到聊天行）
                if (tapTry == 0 && (blind || now - stepAt > 2500)) {
                    int w = getResources().getDisplayMetrics().widthPixels;
                    int h = getResources().getDisplayMetrics().heightPixels;
                    int x = (int) (w * 0.81f);
                    int y = (int) (h * 0.068f);
                    log("按坐标点放大镜 " + x + "," + y);
                    tap(x, y);
                    tapTry = 1;
                    stepAt = now;
                    return;
                }
                // ④ 老版微信：首页有一条宽的搜索栏
                if (!barTried) {
                    AccessibilityNodeInfo bar = topBar(root);
                    if (bar != null) {
                        Rect br = new Rect();
                        bar.getBoundsInScreen(br);
                        log("按结构找到顶部栏 top=" + br.top + " bottom=" + br.bottom
                                + " w=" + br.width() + " h=" + br.height());
                        barTried = true;
                        if (click(bar)) {
                            setStep(S_INPUT, 800);
                            return;
                        }
                    }
                }
                // ⑤ 只有确认是停在某个聊天里（有输入框）才返回，绝不盲退把微信顶出去
                if (backCount < 1 && now - stepAt > 4000 && findByClass(root, "EditText") != null) {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                    backCount++;
                    stepAt = now;
                    log("从聊天页退回主列表");
                    return;
                }
                // ⑥ 还是找不到，把顶部结构打进日志，方便下次对症改
                if (now - stepAt > 6000 && !dumped) {
                    dumped = true;
                    log("顶部结构：" + describeTop(root));
                }
                if (now - stepAt > 15000) abort("找不到搜索入口｜" + lastProbe);
                break;
            }

            case S_INPUT: {
                AccessibilityNodeInfo et = findByClass(root, "EditText");
                if (et == null) et = findDesc(root, "搜索");
                if (et != null) {
                    Bundle b = new Bundle();
                    b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, target);
                    boolean ok;
                    try {
                        ok = et.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
                    } catch (Throwable t) {
                        ok = false;
                    }
                    if (!ok) {
                        click(et);
                        try {
                            et.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
                        } catch (Throwable ignored) {
                        }
                    }
                    log("输入关键词：" + target);
                    setStep(S_RESULT, 1200);
                    return;
                }
                if (now - stepAt > 6000) abort("没出现搜索输入框｜" + probe(root));
                break;
            }

            case S_RESULT: {
                AccessibilityNodeInfo hit = findText(root, false, target);
                if (hit == null && now - stepAt > 1000) hit = findText(root, true, target);
                if (hit != null && click(hit)) {
                    log("点开搜索结果");
                    setStep(S_MORE, 1600);
                    return;
                }
                if (now - stepAt > 4500) {
                    AccessibilityNodeInfo first = firstResult(root);
                    if (first != null && click(first)) {
                        log("点开第一个结果");
                        setStep(S_MORE, 1600);
                        return;
                    }
                }
                if (now - stepAt > 14000) abort("搜不到这个联系人");
                break;
            }

            case S_MORE: {
                AccessibilityNodeInfo more = findDesc(root, "更多功能");
                if (more == null) more = findDesc(root, "更多");
                if (more != null && click(more)) {
                    log("展开「+」面板");
                    setStep(S_MENU, 900);
                    return;
                }
                if (now - stepAt > 12000) abort("没进到聊天页（找不到 + 号）");
                break;
            }

            case S_MENU: {
                AccessibilityNodeInfo v = findText(root, true, "视频通话");
                if (v != null && click(v)) {
                    log("点了面板里的「视频通话」");
                    setStep(S_DIALOG, 1000);
                    return;
                }
                if (now - stepAt > 10000) abort("面板里没有「视频通话」");
                break;
            }

            case S_DIALOG: {
                if (findText(root, true, "挂断") != null || findDesc(root, "挂断") != null) {
                    log("已经进入通话界面");
                    setStep(wantSpeaker ? S_SPEAKER : S_UNMUTE, 700);
                    return;
                }
                AccessibilityNodeInfo v = findText(root, true, "视频通话");
                if (v != null && click(v)) {
                    log("确认发起视频通话");
                    maxVolume();
                    setStep(wantSpeaker ? S_SPEAKER : S_UNMUTE, 2300);
                    return;
                }
                if (now - stepAt > 10000) abort("没出现视频/语音选择框");
                break;
            }

            case S_SPEAKER: {
                AccessibilityNodeInfo sp = findText(root, true, "免提");
                if (sp == null) sp = findDesc(root, "免提", "扬声器");
                if (sp != null && click(sp)) {
                    log("已点免提");
                    setStep(S_UNMUTE, 300);
                    return;
                }
                if (now - stepAt > 15000) {
                    log("没找到免提按钮（不影响通话，跳过）");
                    setStep(S_UNMUTE, 0);
                }
                break;
            }

            case S_UNMUTE: {
                if (unmuteDone) { finishFlow("完成"); return; }
                if (unmuteAt == 0L) unmuteAt = now;
                if (!pkg.equals(WX)) {
                    if (now - unmuteAt > 6000) { log("静音检查：前台不是微信，跳过"); finishFlow("完成"); }
                    return;
                }
                AccessibilityNodeInfo mute = findMuteButton(root);
                if (mute != null && click(mute)) {
                    log("静音按钮已点掉（原本是静音状态）");
                    unmuteDone = true;
                    finishFlow("完成");
                    return;
                }
                if (now - unmuteAt > 7000) {
                    log("静音检查：没找到「处于静音」的按钮，视为本来就没静音，跳过");
                    finishFlow("完成");
                }
                break;
            }

            case S_DONE: {
                finishFlow("完成");
                break;
            }

            case S_REPLAY: {
                // 系统权限弹窗（相机/麦克风）先点掉，绝不按回放脚本乱点
                if (pkg.contains("permissioncontroller") || pkg.contains("packageinstaller")
                        || pkg.contains("lbe.security")) {
                    AccessibilityNodeInfo ok = findText(root, true, "始终允许", "仅在使用中允许", "允许", "本次允许");
                    if (ok != null && click(ok)) {
                        log("回放中：点了系统授权");
                        stepAt = now;
                    }
                    return;
                }
                if (!pkg.equals(WX)) {
                    if (now - stepAt > 10000) abort("回放时前台不是微信（" + pkg + "）");
                    return;
                }
                // 兜底：搜索阶段把名字直接写进顶部搜索框，防止剪贴板被清导致搜不到人。
                // 只在回放前半段尝试，进聊天页后顶部不再有 EditText，不会误伤发消息框。
                if (playIdx < playSteps.size() - 2) fillSearchBox(root);
                if (playIdx >= playSteps.size()) {
                    // 最后一步点完后已在下方安排延时切到 S_UNMUTE，这里只等待，不重复切
                    return;
                }
                List<int[]> group = playSteps.get(playIdx);
                float f = speedFactor();
                if (playPt == 0) {
                    // 每组开头：先等界面反应过来（第一步要等微信冷启动）
                    long wait = (long) ((playIdx == 0 ? 2600 : 950) * f);
                    if (now - stepAt < wait) return;
                    int[] p = group.get(0);
                    tap(p[0], p[1]);
                    log("回放 第 " + (playIdx + 1) + "/" + playSteps.size() + " 步 → " + p[0] + "," + p[1]
                            + (group.size() > 1 ? "（这步共 " + group.size() + " 下）" : ""));
                    playPt = 1;
                    stepAt = now;
                    if (group.size() == 1) {
                        playIdx++;
                        playPt = 0;
                    }
                } else {
                    // 组内：按录制时的间隔连点，最长压到 700ms
                    long wait = Math.min(700, Math.max(120, group.get(playPt - 1)[2]));
                    if (now - stepAt < wait) return;
                    int[] p = group.get(playPt);
                    tap(p[0], p[1]);
                    playPt++;
                    stepAt = now;
                    if (playPt >= group.size()) {
                        playIdx++;
                        playPt = 0;
                    }
                }
                if (playIdx >= playSteps.size()) {
                    // 回放最后一步之后交给 S_UNMUTE：先在通话页找静音键，再结束
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (running) {
                                unmuteAt = 0L;
                                step = S_UNMUTE;
                                stepAt = System.currentTimeMillis();
                            }
                        }
                    }, (long) (1800 * f));
                }
                break;
            }
        }
    }

    private String nameOf(int s) {
        switch (s) {
            case S_WAIT_WX: return "等待微信";
            case S_SEARCH: return "找搜索入口";
            case S_INPUT: return "输入关键词";
            case S_RESULT: return "点搜索结果";
            case S_MORE: return "找 + 按钮";
            case S_MENU: return "选视频通话";
            case S_DIALOG: return "确认视频通话";
            case S_SPEAKER: return "开免提";
            case S_REPLAY: return "回放示教 " + playIdx + "/" + playSteps.size();
            case S_UNMUTE: return "通话页取消静音";
            default: return "结束";
        }
    }

    private void setStep(int s, long delay) {
        step = s;
        lastStepName = nameOf(s);
        stepAt = System.currentTimeMillis() + delay;
    }

    private void abort(String why) {
        log("!! 中止：" + why);
        finishFlow("中止：" + why);
    }

    private void finishFlow(String reason) {
        running = false;
        handler.removeCallbacks(ticker);
        // 接通前后都再补一次：音量拉满 + 确保没静音
        if (reason.contains("完成")) {
            maxVolume();
            forceUnmute();
        }
        log("=== 结束：" + reason);
        lastStepName = "结束";
        try {
            String text = "【见一面 日志】\n" + logTail(30);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("wxcall", text));
        } catch (Throwable ignored) {
        }
        try {
            Toast.makeText(getApplicationContext(), "流程" + reason + "，日志已复制", Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(120);
        } catch (Throwable ignored) {
        }
    }

    // ---------------- 节点查找与点击 ----------------

    private boolean match(AccessibilityNodeInfo n, boolean contains, String[] keys) {
        if (n == null) return false;
        String cls = n.getClassName() == null ? "" : n.getClassName().toString();
        if (cls.contains("EditText")) return false;
        CharSequence t = n.getText();
        if (t == null) return false;
        String s = t.toString().trim();
        if (s.length() == 0) return false;
        for (String k : keys) {
            if (k == null || k.length() == 0) continue;
            if (contains ? s.contains(k) : s.equals(k)) return true;
        }
        return false;
    }

    /**
     * 在微信通话页找「当前处于静音状态」的麦克风按钮。
     *
     * 安全原则（很重要）：
     *  - 只在描述/文本明确含「已静音 / 静音中 / 打开麦克风 / 取消静音」时才动手，
     *    绝不因为看到「静音」两个字就点——那样会把本来没静音的通话点成静音。
     *  - 含「挂断 / 结束 / 拒绝 / 摄像头 / 关闭视频 / 扬声器 / 免提」的节点一律排除。
     *  - 读不到节点信息就返回 null，由调用方超时跳过，绝不盲点。
     */
    private AccessibilityNodeInfo findMuteButton(AccessibilityNodeInfo root) {
        if (root == null) return null;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 4000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            try {
                CharSequence cd = n.getContentDescription();
                CharSequence tx = n.getText();
                String desc = cd == null ? "" : cd.toString();
                String txt = tx == null ? "" : tx.toString();
                String all = desc + " " + txt;
                if (all.length() > 0) {
                    boolean danger = all.contains("挂断") || all.contains("结束通话")
                            || all.contains("拒绝") || all.contains("摄像头")
                            || all.contains("关闭视频") || all.contains("扬声器")
                            || all.contains("免提") || all.contains("切换");
                    // 只认「已经静音」的语义；checked/selected 也作为辅助判断
                    boolean saysMuted = all.contains("已静音") || all.contains("静音中")
                            || all.contains("打开麦克风") || all.contains("取消静音")
                            || all.contains("解除静音") || all.contains("unmute");
                    boolean looksMute = all.contains("麦克风") || all.contains("静音")
                            || all.toLowerCase().contains("mute");
                    boolean checkedMuted = false;
                    try { checkedMuted = looksMute && (n.isChecked() || n.isSelected()); }
                    catch (Throwable ignored) {}
                    if (!danger && looksMute && (saysMuted || checkedMuted)) {
                        return n;
                    }
                }
                int cnt = n.getChildCount();
                for (int i = 0; i < cnt; i++) {
                    AccessibilityNodeInfo c = n.getChild(i);
                    if (c != null) q.add(c);
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private AccessibilityNodeInfo findText(AccessibilityNodeInfo root, boolean contains, String... keys) {
        return bfs(root, 0, contains, keys);
    }

    private AccessibilityNodeInfo findDesc(AccessibilityNodeInfo root, String... keys) {
        return bfs(root, 1, true, keys);
    }

    private AccessibilityNodeInfo findByClass(AccessibilityNodeInfo root, String cls) {
        return bfs(root, 2, true, new String[]{cls});
    }

    private AccessibilityNodeInfo bfs(AccessibilityNodeInfo root, int mode, boolean contains, String[] keys) {
        if (root == null) return null;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 6000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            if (mode == 0) {
                if (match(n, contains, keys)) return n;
            } else if (mode == 1) {
                CharSequence d = n.getContentDescription();
                if (d != null) {
                    String s = d.toString();
                    for (String k : keys) {
                        if (s.contains(k)) return n;
                    }
                }
            } else {
                String c = n.getClassName() == null ? "" : n.getClassName().toString();
                if (c.contains(keys[0])) return n;
            }
            int cnt = n.getChildCount();
            for (int i = 0; i < cnt; i++) {
                AccessibilityNodeInfo ch;
                try {
                    ch = n.getChild(i);
                } catch (Throwable t) {
                    ch = null;
                }
                if (ch != null) q.add(ch);
            }
        }
        return null;
    }

    /** 会话列表里文本完全等于 text 的那一行（不依赖具体容器类型，兼容各家微信版本） */
    private AccessibilityNodeInfo rowInList(AccessibilityNodeInfo root, String text) {
        if (text == null || text.length() == 0 || root == null) return null;
        int h = getResources().getDisplayMetrics().heightPixels;
        AccessibilityNodeInfo best = null;
        int bestTop = Integer.MAX_VALUE;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 6000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            try {
                CharSequence t = n.getText();
                if (t != null && t.toString().trim().equals(text)) {
                    String cls = n.getClassName() == null ? "" : n.getClassName().toString();
                    if (!cls.contains("EditText")) {
                        Rect r = new Rect();
                        n.getBoundsInScreen(r);
                        if (r.height() > 0 && r.height() < h * 0.14 && r.top < bestTop) {
                            best = n;
                            bestTop = r.top;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c;
                try {
                    c = n.getChild(i);
                } catch (Throwable e) {
                    c = null;
                }
                if (c != null) q.add(c);
            }
        }
        return best;
    }

    /** 媒体音量拉满，免提听得清；顺带把通话音量也顶到最大（系统允许才生效） */
    private void maxVolume() {
        try {
            android.media.AudioManager am =
                    (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return;
            int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
            am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, max, 0);
            log("媒体音量已拉满");
            try {
                int vmax = am.getStreamMaxVolume(android.media.AudioManager.STREAM_VOICE_CALL);
                am.setStreamVolume(android.media.AudioManager.STREAM_VOICE_CALL, vmax, 0);
                log("通话音量已拉满");
            } catch (Throwable ignored) {
            }
        } catch (Throwable t) {
            log("调音量失败：" + t);
        }
    }

    /**
     * 取消静音：把系统麦克风强制取消静音（隐藏 API，用反射调）。
     * 注意范围——它能保证「系统层面没被静音」，但微信自己界面里那个「静音」按钮按下了，
     * 属于微信内部状态，只能靠示教再点一下。
     */
    private String forceUnmute() {
        StringBuilder r = new StringBuilder();
        try {
            android.media.AudioManager am =
                    (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return "拿不到音频服务";
            boolean done = false;
            try {
                java.lang.reflect.Method m = android.media.AudioManager.class
                        .getMethod("setMicrophoneMute", boolean.class);
                m.invoke(am, false);
                done = true;
            } catch (Throwable ignored) {
            }
            try {
                java.lang.reflect.Method m = android.media.AudioManager.class
                        .getMethod("setMicrophoneMute", boolean.class, String.class);
                m.invoke(am, false, getPackageName());
                done = true;
            } catch (Throwable ignored) {
            }
            boolean muted = false;
            try {
                muted = am.isMicrophoneMute();
            } catch (Throwable ignored) {
            }
            r.append(done ? "已调用取消静音" : "系统不给调（反射被拒）");
            r.append(muted ? "；但麦克风仍是静音状态" : "；麦克风当前未静音");
        } catch (Throwable t) {
            r.append("失败：").append(t);
        }
        log("取消静音：" + r);
        return r.toString();
    }

    /** 配置页的音频自测按钮 */
    public String audioCheck() {
        maxVolume();
        return forceUnmute() + "；音量已拉满。"
                + "\n微信通话页里的「静音」是微信自己的状态，系统层改不了；"
                + "实际发起通话时会自动在通话页找静音按钮点掉（只在确认处于静音时才点）。";
    }

    /** 自检：这台机器上无障碍到底能读到多少东西（节点数/可见数/文本数/描述数/可点数+样例） */
    private String probe(AccessibilityNodeInfo root) {
        if (root == null) return "root=null";
        int nodes = 0, vis = 0, texts = 0, descs = 0, clk = 0, guard = 0;
        StringBuilder sample = new StringBuilder();
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        while (!q.isEmpty() && guard++ < 5000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            nodes++;
            try {
                if (n.isVisibleToUser()) vis++;
                CharSequence t = n.getText();
                if (t != null && t.length() > 0) {
                    texts++;
                    if (texts <= 5) sample.append(t).append('|');
                }
                CharSequence d = n.getContentDescription();
                if (d != null && d.length() > 0) descs++;
                if (n.isClickable()) clk++;
            } catch (Throwable ignored) {
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c;
                try {
                    c = n.getChild(i);
                } catch (Throwable e) {
                    c = null;
                }
                if (c != null) q.add(c);
            }
        }
        String cls = root.getClassName() == null ? "?" : root.getClassName().toString();
        cls = cls.substring(cls.lastIndexOf('.') + 1);
        return "root=" + cls + " 子=" + root.getChildCount() + " 节点=" + nodes + " 可见=" + vis
                + " 文本=" + texts + " 描述=" + descs + " 可点=" + clk
                + (sample.length() > 0 ? " 例=" + sample : "");
    }

    /** 新版微信首页：标题栏右上角的放大镜图标（点它才进搜索页），排除它右边的「+」 */
    private AccessibilityNodeInfo topRightIcon(AccessibilityNodeInfo root) {
        if (root == null) return null;
        int h = getResources().getDisplayMetrics().heightPixels;
        int w = getResources().getDisplayMetrics().widthPixels;
        float d = getResources().getDisplayMetrics().density;
        AccessibilityNodeInfo best = null;
        int bestX = Integer.MAX_VALUE;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 4000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            try {
                if (n.isClickable()) {
                    Rect r = new Rect();
                    n.getBoundsInScreen(r);
                    if (r.centerX() > w * 0.6
                            && r.centerY() < h * 0.12
                            && r.width() < w * 0.3
                            && r.height() < h * 0.12
                            && r.width() > 20 * d) {
                        CharSequence cd = n.getContentDescription();
                        String ds = cd == null ? "" : cd.toString();
                        boolean isPlus = ds.contains("更多") || ds.contains("加号");
                        if (!isPlus && r.centerX() < bestX) {
                            best = n;
                            bestX = r.centerX();
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c;
                try {
                    c = n.getChild(i);
                } catch (Throwable e) {
                    c = null;
                }
                if (c != null) q.add(c);
            }
        }
        return best;
    }

    /** 顶部那条「搜索」栏：宽、可点、不在列表里、位置最靠上（不会误点聊天行） */
    private AccessibilityNodeInfo topBar(AccessibilityNodeInfo root) {
        if (root == null) return null;
        int h = getResources().getDisplayMetrics().heightPixels;
        int w = getResources().getDisplayMetrics().widthPixels;
        AccessibilityNodeInfo best = null;
        Rect bestRect = new Rect();
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            try {
                if (n.isClickable() && !insideList(n)) {
                    Rect r = new Rect();
                    n.getBoundsInScreen(r);
                    if (r.top > h * 0.02 && r.bottom < h * 0.13
                            && r.width() > w * 0.5
                            && r.height() > h * 0.02 && r.height() < h * 0.09) {
                        if (best == null || r.top < bestRect.top) {
                            best = n;
                            bestRect = r;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c;
                try {
                    c = n.getChild(i);
                } catch (Throwable e) {
                    c = null;
                }
                if (c != null) q.add(c);
            }
        }
        return best;
    }

    private boolean insideList(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo p = n;
        int up = 0;
        while (p != null && up++ < 8) {
            String c = p.getClassName() == null ? "" : p.getClassName().toString();
            if (c.contains("RecyclerView") || c.contains("ListView") || c.contains("AbsListView")) return true;
            try {
                p = p.getParent();
            } catch (Throwable t) {
                p = null;
            }
        }
        return false;
    }

    /** 诊断用：把顶部节点结构打进日志 */
    private String describeTop(AccessibilityNodeInfo root) {
        StringBuilder sb = new StringBuilder();
        int h = getResources().getDisplayMetrics().heightPixels;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        int count = 0;
        while (!q.isEmpty() && guard++ < 3000 && count < 12) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            try {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                if (r.top < h * 0.16 && r.width() > 40) {
                    CharSequence t = n.getText();
                    CharSequence d = n.getContentDescription();
                    String cls = n.getClassName() == null ? "?" : n.getClassName().toString();
                    cls = cls.substring(cls.lastIndexOf('.') + 1);
                    sb.append('[').append(cls)
                            .append(" t=").append(r.top).append('-').append(r.bottom)
                            .append(" c=").append(n.isClickable() ? 1 : 0)
                            .append(" text=").append(t == null ? "" : t)
                            .append(" desc=").append(d == null ? "" : d)
                            .append("] ");
                    count++;
                }
            } catch (Throwable ignored) {
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c;
                try {
                    c = n.getChild(i);
                } catch (Throwable e) {
                    c = null;
                }
                if (c != null) q.add(c);
            }
        }
        return sb.length() == 0 ? "（顶部没读到节点）" : sb.toString();
    }

    private AccessibilityNodeInfo firstResult(AccessibilityNodeInfo root) {
        AccessibilityNodeInfo rv = lastOfClass(root, "RecyclerView");
        if (rv == null) rv = lastOfClass(root, "ListView");
        if (rv == null || rv.getChildCount() == 0) return null;
        return rv.getChild(0);
    }

    private AccessibilityNodeInfo lastOfClass(AccessibilityNodeInfo root, String cls) {
        if (root == null) return null;
        AccessibilityNodeInfo found = null;
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 6000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            String c = n.getClassName() == null ? "" : n.getClassName().toString();
            if (c.contains(cls) && n.isVisibleToUser()) found = n;
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch;
                try {
                    ch = n.getChild(i);
                } catch (Throwable t) {
                    ch = null;
                }
                if (ch != null) q.add(ch);
            }
        }
        return found;
    }

    private boolean click(AccessibilityNodeInfo node) {
        if (node == null) return false;
        AccessibilityNodeInfo cur = node;
        int up = 0;
        while (cur != null && up++ < 8) {
            if (cur.isClickable()) {
                try {
                    if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
                } catch (Throwable ignored) {
                }
                break;
            }
            try {
                cur = cur.getParent();
            } catch (Throwable t) {
                cur = null;
            }
        }
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        if (r.width() <= 0 || r.height() <= 0) return false;
        return tap(r.centerX(), r.centerY());
    }

    private boolean tap(int x, int y) {
        try {
            Path p = new Path();
            p.moveTo(Math.max(1, x), Math.max(1, y));
            GestureDescription gd = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(p, 0, 60))
                    .build();
            return dispatchGesture(gd, null, null);
        } catch (Throwable t) {
            return false;
        }
    }
}
