package com.marx.wxcall;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/**
 * 结构照着微信来：
 *   底部四个 tab —— 应用 / 添加 / 设置 / 帮助
 *   应用页是一列大方块卡（一张卡一个人：大图 + 名字 + 状态 + 「拨一下」）
 *   点卡片进「某个人」页；添加 tab 打开同一页的空白版
 *   权限没齐时先压一张权限页，齐了自动放进来
 * 图标全用 LIcon 自己画的细线条，不引图片资源。
 */
public class ConfigActivity extends Activity {

    private static final int REQ_PICK = 1001;
    private static final String KEY_PIN = "perm_pin_ok";
    private static final String KEY_PIN_TOUCHED = "perm_pin_touched";
    private static final String KEY_RESTRICT = "perm_restrict_ok";

    private static final int V_PERM = 0, V_LIST = 1, V_DETAIL = 2, V_SET = 3, V_HELP = 4;
    private static final int V_ONBOARD = 5;
    private static final int V_SET_SUB = 6;   // 设置二级页：自检与诊断
    private static final String KEY_ONBOARD_DONE = "onboard_done";
    private static final String KEY_PERM_SKIPPED = "perm_skipped";  // 跳过授权后允许先进应用看看
    private int view = V_PERM;
    private int tab = 0;
    // 权限页/引导页是从哪一页进来的：-1 表示首次流程（返回=退出），否则返回到来源页
    private int permBackTo = -1, onboardBackTo = -1;
    private LinearLayout permBackBar, onboardBackBar;
    private View permSkipBtn;

    private LinearLayout host, bar;
    private FrameLayout content;
    private ScrollView pPerm, pList, pDetail, pSet, pHelp;
    private ScrollView pOnboard;
    private ScrollView pSetSub;
    private View[] demoFrames = new View[3];   // 三张独立的演示卡
    private TextView[] demoDots = new TextView[3];
    private FrameLayout demoStage;             // 叠放三帧的容器
    private int demoStep = 0;

    private LIcon[] tabIcons = new LIcon[4];
    private TextView[] tabTexts = new TextView[4];
    private View[] tabLines = new View[4];   // 选中下划线，一眼看清在哪一页

    private TextView tvRestrict, tvPin, tvAcc, tvStepTip, tvOverlayGuide;
    private View btnStepRestrict, btnStepAcc;
    private LinearLayout phHint;
    private LinearLayout cPhoto, cName, cTeach, cHome;
    private TextView dTagPhoto, dTagName, dTagTeach, dTagHome;

    private LinearLayout llList;
    private String listSig = "";

    private ImageView dBanner;
    private TextView dTitle, dTeachState;
    private FloatLabelEdit etName;
    private CheckBox cbSpeaker;
    private View btnDTeach, btnDClear, btnDIcon, btnDTest, btnDDelete;

    private TextView tvSpeed;

    private String photoPath = "";
    private String currentName = "";

    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());

    // 引导页的三帧演示：点照片 → 打开微信 → 视频通话，循环播放
    private static final int[] DEMO_ICONS = {LIcon.IMAGE, LIcon.PHONE, LIcon.CHECK};
    private static final String[] DEMO_TITLES = {"点一下亲人的照片", "自动打开微信，找到这个人", "直接进入视频通话"};
    private static final String[] DEMO_SUBS = {
            "桌面上那张大方块，就是给他的快捷入口",
            "不用自己翻通讯录，也不用记步骤",
            "接通后免提、音量都会调好"
    };
    private final Runnable demoRunner = new Runnable() {
        @Override
        public void run() {
            if (view != V_ONBOARD || demoStage == null) return;
            showDemo((demoStep + 1) % 3, 1);
            ui.postDelayed(this, 2600);
        }
    };

    /** 重置自动轮播计时：手动切换后重新 countdown，避免刚滑完就自动跳 */
    private void resetDemoTimer() {
        ui.removeCallbacks(demoRunner);
        if (view == V_ONBOARD) ui.postDelayed(demoRunner, 2600);
    }

    /**
     * 切到第 index 帧。dir=1 新帧从右进、旧帧往左出；dir=-1 反过来。
     * 三帧是独立视图叠在 demoStage 里，切换靠平移+淡入，圆点同步高亮。
     */
    private void showDemo(int index, int dir) {
        if (demoStage == null) return;
        index = (index + 3) % 3;
        final int prev = demoStep;
        demoStep = index;

        // 圆点跟着走
        for (int i = 0; i < 3; i++) {
            if (demoDots[i] == null) continue;
            demoDots[i].setTextColor(i == index ? C_PRIMARY : C_LINE);
        }

        if (prev == index) return;
        View out = demoFrames[prev];
        View in = demoFrames[index];

        float w = demoStage.getWidth() > 0 ? demoStage.getWidth() : dip(280);
        out.animate().translationX(-dir * w * 0.25f).alpha(0f).setDuration(Ui.D_MID)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        demoFrames[prev].setVisibility(View.GONE);
                        demoFrames[prev].setTranslationX(0);
                        demoFrames[prev].setAlpha(1f);
                    }
                }).start();

        in.setVisibility(View.VISIBLE);
        in.setAlpha(0f);
        in.setTranslationX(dir * w * 0.25f);
        in.animate().translationX(0).alpha(1f).setDuration(Ui.D_MID)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    /** 首次进入引导页时摆好第一帧 */
    private void applyDemoFrame() {
        if (demoStage == null) return;
        for (int i = 0; i < 3; i++) {
            if (demoFrames[i] == null) continue;
            demoFrames[i].setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            demoFrames[i].setAlpha(1f);
            demoFrames[i].setTranslationX(0);
        }
        for (int i = 0; i < 3; i++) {
            if (demoDots[i] == null) continue;
            demoDots[i].setTextColor(i == 0 ? C_PRIMARY : C_LINE);
        }
        demoStep = 0;
    }

    private final Runnable refresher = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            ui.postDelayed(this, 1500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        host = new LinearLayout(this);
        host.setOrientation(LinearLayout.VERTICAL);
        host.setBackgroundColor(C_BG);

        content = new SwipeFrame(this);
        content.setBackgroundColor(C_BG);
        host.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        pOnboard = buildOnboardPage();
        pPerm = buildPermPage();
        pList = buildListPage();
        pDetail = buildDetailPage();
        pSet = buildSettingsPage();
        pSetSub = buildSubSettingsPage();
        pHelp = buildHelpPage();

        content.addView(pOnboard, fullLp());
        content.addView(pPerm, fullLp());
        content.addView(pList, fullLp());
        content.addView(pDetail, fullLp());
        content.addView(pSet, fullLp());
        content.addView(pSetSub, fullLp());
        content.addView(pHelp, fullLp());

        host.addView(buildBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(host);

        // 首次进入先看引导；看过了就直接进应用（不强制卡授权）
        boolean onboardDone = Prefs.flag(this, KEY_ONBOARD_DONE);
        view = onboardDone ? V_LIST : V_ONBOARD;
        showView();
        refreshStatus();
        if (!onboardDone) {
            applyDemoFrame();
            ui.postDelayed(demoRunner, 1800);
        }
        fromIntent(getIntent());
    }

    private LinearLayout.LayoutParams fullLp() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    @Override
    protected void onResume() {
        super.onResume();
        GuideOverlay.hide();          // 回到应用就把系统页上的引导卡片收起来
        refreshStatus();
        ui.removeCallbacks(refresher);
        ui.postDelayed(refresher, 1500);
        ui.removeCallbacks(demoRunner);
        if (view == V_ONBOARD) ui.postDelayed(demoRunner, 1800);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(refresher);
        ui.removeCallbacks(demoRunner);
        // 注意：这里不能 hide 浮层，跳到系统设置页时正是要它留在那儿
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        GuideOverlay.hide();
    }

    // ==================== 示教结束回传 ====================

    public static final String EXTRA_SAVED_STEPS = "saved_steps";
    public static final String EXTRA_SAVED_PTS = "saved_pts";
    public static final String EXTRA_SAVED_WHO = "saved_who";

    private void fromIntent(Intent it) {
        if (it == null) return;
        int steps = it.getIntExtra(EXTRA_SAVED_STEPS, -1);
        if (steps < 0) return;
        final int pts = it.getIntExtra(EXTRA_SAVED_PTS, steps);
        final String who = it.getStringExtra(EXTRA_SAVED_WHO);
        it.removeExtra(EXTRA_SAVED_STEPS);
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                String w = who == null ? "" : who;
                if (w.length() > 0) openDetail(w);
                showSavedCard(steps, pts, w);
            }
        }, 260);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        fromIntent(intent);
    }

    private void showSavedCard(int steps, int pts, String who) {
        if (isFinishing()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dip(S_SEC), dip(S_LG), dip(S_SEC), dip(S_LG));
        box.addView(text("录好了", F_PAGE, C_GREEN, true));

        String line = "给「" + who + "」录了 " + steps + " 步";
        if (pts > steps) line += "，一共点了 " + pts + " 下";
        TextView m = text(line + "。", F_BODY, C_SUB, false);
        m.setPadding(0, dip(S_SM), 0, 0);
        box.addView(m);
        TextView m2 = text("最后一步：把这个人放到桌面，以后点一下就能打。", F_BODY, C_TEXT, false);
        m2.setPadding(0, dip(S_SM), 0, dip(S_LG));
        box.addView(m2);

        final AlertDialog d = new AlertDialog.Builder(this).setView(box).setCancelable(true).create();

        // 关键一步提到最前、做成主按钮
        box.addView(btn2("添加到桌面组件", "大块头好按，点一下直接给「" + who + "」打视频",
                true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                addWidget();
            }
        }), btnLp());

        box.addView(btn2("先跑一遍试试", "会真的拨出去，接通后记得挂断", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                testRun();
            }
        }), btnSmallLp());

        box.addView(btn2("接着录另一个人", "跳到空白页，重新填名字", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                newPerson();
            }
        }), btnSmallLp());

        box.addView(btn2("先这样，回应用", "", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                toList();
            }
        }), btnSmallLp());

        d.show();
    }

    // ==================== 配色与小工具 ====================

    // 白底 + 清晰绿主色，橙色只做小点缀；选中态靠下划线，颜色不靠猜
    // ============ 统一设计规范：色号与尺寸全部来自 Ui.java ============
    // 这里只留别名，业务代码里不再出现第二份色值定义；色号一个都没改
    private static final int C_BG = Ui.BG;
    private static final int C_CARD = Ui.CARD;
    private static final int C_TEXT = Ui.TEXT;
    private static final int C_SUB = Ui.SUB;
    private static final int C_PRIMARY = Ui.PRIMARY;
    private static final int C_PRIMARY_DEEP = Ui.PRIMARY_DEEP;
    private static final int C_PRIMARY_SOFT = Ui.PRIMARY_SOFT;
    private static final int C_GREEN = Ui.DONE;
    private static final int C_GREEN_SOFT = Ui.PRIMARY_SOFT;
    private static final int C_RED = Ui.DANGER;
    private static final int C_AMBER = Ui.TODO;
    private static final int C_AMBER_SOFT = Ui.PRIMARY_SOFT;
    private static final int C_LINE = Ui.LINE;
    private static final int C_PLACEHOLDER = Ui.PLACEHOLDER;
    private static final int C_TODO = Ui.TODO;
    private static final int C_DONE = Ui.DONE;
    private static final int R_CARD = Ui.R_CARD;
    private static final int R_PILL = Ui.R_PILL;
    private static final int S_XS = Ui.S_XS, S_SM = Ui.S_SM, S_MD = Ui.S_MD,
            S_LG = Ui.S_LG, S_SEC = Ui.S_SEC;
    private static final int F_TITLE = Ui.F_TITLE, F_BODY = Ui.F_BODY,
            F_SUB = Ui.F_SUB, F_BTN = Ui.F_BTN, F_PILL = Ui.F_PILL;
    private static final int F_PAGE = Ui.F_PAGE, F_DISPLAY = Ui.F_DISPLAY;

    private GradientDrawable roundBg(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dip(radiusDp));
        return g;
    }

    private GradientDrawable strokeBg(int stroke, int fill, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(dip(S_XS), stroke);
        g.setCornerRadius(dip(radiusDp));
        return g;
    }

    /** 主按钮：绿色纯色实心，按下去整体变深（不再是渐变） */
    private GradientDrawable primaryBg(boolean pressed) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(pressed ? C_PRIMARY_DEEP : C_PRIMARY);
        g.setCornerRadius(dip(R_CARD));
        return g;
    }

    /** 统一的按压回弹反馈 */
    private void pressFeedback(View v) {
        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(Ui.D_FAST)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(Ui.D_FAST).start();
                    }
                }).start();
    }

    /** 淡入 + 轻微上移，内容像是轻轻浮上来 */
    private void fadeIn(View v, int delayMs) {
        v.setAlpha(0f);
        v.setTranslationY(dip(S_MD));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delayMs)
                .setDuration(Ui.D_SLOW)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    private TextView text(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dip(3), 1f);
        return t;
    }

    private LIcon icon(int type, int sizeDp, int color) {
        LIcon v = new LIcon(this);
        v.type(type).color(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(dip(sizeDp), dip(sizeDp)));
        return v;
    }

    /** 主/次按钮：两行——第一行做什么，第二行会怎样 */
    private View btn2(String title, String sub, boolean primary, final View.OnClickListener l) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        if (primary) {
            v.setBackground(primaryBg(false));
            v.setElevation(dip(3));
        } else {
            v.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        }
        v.setPadding(dip(S_LG), dip(S_LG), dip(S_LG), dip(S_LG));
        v.setMinimumHeight(dip(54));

        TextView t1 = text(title, F_BTN, primary ? Color.WHITE : C_TEXT, true);
        t1.setGravity(Gravity.CENTER);
        v.addView(t1);

        if (sub != null && sub.length() > 0) {
            TextView t2 = text(sub, F_SUB, primary ? 0xE6FFFFFF : C_SUB, false);
            t2.setGravity(Gravity.CENTER);
            t2.setPadding(0, dip(S_XS), 0, 0);
            v.addView(t2);
        }
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (primary) {
                    if (a == MotionEvent.ACTION_DOWN) v.setBackground(primaryBg(true));
                    else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                        v.setBackground(primaryBg(false));
                }
                if (a == MotionEvent.ACTION_UP) pressFeedback(v);
                return false;
            }
        });
        v.setOnClickListener(l);
        return v;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        c.setElevation(dip(3));
        c.setPadding(dip(S_LG), dip(S_LG), dip(S_LG), dip(S_LG));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dip(S_MD);
        parent.addView(c, lp);
        return c;
    }

    private void cardTitle(LinearLayout c, String title, String hint) {
        c.addView(text(title, F_TITLE, C_TEXT, true));
        if (hint != null && hint.length() > 0) {
            TextView h = text(hint, F_SUB, C_SUB, false);
            h.setPadding(0, dip(S_XS), 0, 0);
            c.addView(h);
        }
    }

    /**
     * 带完成状态标签的卡片标题：标题行右侧一枚胶囊，未完成白底、已完成绿底。
     * 返回标签引用，供 refreshDetailState() 刷新。
     */
    private TextView stateTag(LinearLayout c, int iconType, String title, String hint) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(icon(iconType, Ui.ICON, C_PRIMARY));
        TextView t = text(title, F_TITLE, C_TEXT, true);
        t.setPadding(dip(S_SM), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView tag = text("待完成", F_SUB - 1, C_SUB, false);
        tag.setBackground(strokeBg(C_LINE, C_CARD, R_PILL));
        tag.setPadding(dip(S_MD), dip(S_XS), dip(S_MD), dip(S_XS));
        tag.setSingleLine(true);
        row.addView(tag);
        c.addView(row);
        if (hint != null && hint.length() > 0) {
            TextView h = text(hint, F_SUB, C_SUB, false);
            h.setPadding(0, dip(S_SM), 0, 0);
            c.addView(h);
        }
        return tag;
    }

    /** 卡片换肤：未完成白底浅边框，已完成浅绿底绿边框（不刺眼，保持整体统一） */
    private void paintCard(LinearLayout c, TextView tag, boolean done) {
        if (c != null) {
            c.setBackground(strokeBg(done ? C_PRIMARY : C_LINE,
                    done ? Ui.PRIMARY_TINT : C_CARD, R_CARD));
        }
        if (tag != null) {
            tag.setText(done ? "已完成" : "待完成");
            tag.setTextColor(done ? C_DONE : C_SUB);
            tag.setBackground(done ? strokeBg(C_PRIMARY, C_PRIMARY_SOFT, R_PILL)
                    : strokeBg(C_LINE, C_CARD, R_PILL));
        }
    }

    /** 带图标的卡片标题 */
    private void cardTitleIcon(LinearLayout c, int iconType, String title, String hint) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(icon(iconType, Ui.ICON, C_PRIMARY));
        TextView t = text(title, F_TITLE, C_TEXT, true);
        t.setPadding(dip(S_SM), 0, 0, 0);
        row.addView(t);
        c.addView(row);
        if (hint != null && hint.length() > 0) {
            TextView h = text(hint, F_SUB, C_SUB, false);
            h.setPadding(0, dip(S_XS), 0, 0);
            c.addView(h);
        }
    }

    /** 胶囊按钮：统一白底 + 浅边框 + 全圆角 */
    private TextView pill(String s, int bg, int fg) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(F_PILL);
        t.setTextColor(fg);
        t.setBackground(strokeBg(C_LINE, bg, R_PILL));
        t.setPadding(dip(S_MD), dip(S_SM), dip(S_MD), dip(S_SM));
        return t;
    }

    private ScrollView page() {
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dip(S_LG), dip(S_LG), dip(S_LG), dip(S_LG));
        root.setBackgroundColor(C_BG);
        sv.addView(root);
        return sv;
    }

    private LinearLayout rootOf(ScrollView sv) {
        return (LinearLayout) sv.getChildAt(0);
    }

    private LinearLayout titleRow(String title, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(text(title, F_PAGE, C_TEXT, true));
        if (sub != null && sub.length() > 0) {
            TextView s = text(sub, F_SUB, C_SUB, false);
            s.setPadding(0, dip(S_XS), 0, 0);
            t.addView(s);
        }
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    // ==================== 底栏 ====================

    private View buildBar() {
        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(C_CARD);
        bar.setElevation(dip(S_SM));
        // 顶部两角与卡片圆角一致，避免底栏和面板割裂
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(C_CARD);
        barBg.setCornerRadii(new float[]{
                dip(S_SEC), dip(S_SEC), dip(S_SEC), dip(S_SEC), 0, 0, 0, 0});
        bar.setBackground(barBg);
        // 两侧留白，不紧贴屏幕边缘
        bar.setPadding(dip(S_MD), dip(S_SM), dip(S_MD), dip(S_MD));

        String[] names = {"应用", "添加", "设置", "帮助"};
        int[] icons = {LIcon.APPS, LIcon.PLUS, LIcon.SLIDERS, LIcon.HELP};

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            // 每项上下留白，点击区域够大
            item.setPadding(dip(S_XS), dip(S_SM), dip(S_XS), dip(S_SM));
            item.setMinimumHeight(dip(56));

            // 图标略小于文字，不抢焦点；图标与文字固定间距
            tabIcons[i] = icon(icons[i], Ui.ICON, C_SUB);
            item.addView(tabIcons[i]);

            tabTexts[i] = text(names[i], F_SUB, C_SUB, false);
            tabTexts[i].setGravity(Gravity.CENTER);
            tabTexts[i].setPadding(0, dip(S_XS), 0, 0);
            item.addView(tabTexts[i]);

            tabLines[i] = new View(this);
            tabLines[i].setBackground(roundBg(C_PRIMARY, 3));
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dip(24), dip(3));
            llp.topMargin = dip(S_XS);
            item.addView(tabLines[i], llp);

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onTab(idx);
                }
            });
            // 「应用/添加」与「设置/帮助」分两组：组间留白更大
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i == 2) ilp.leftMargin = dip(S_SM);
            bar.addView(item, ilp);
        }
        return bar;
    }

    private void onTab(int idx) {
        // 添加联系人必须先开权限；从这里进权限页不锁死，随时能跳过回主页
        if (!permReady() && idx == 1) {
            permBackTo = V_LIST;
            view = V_PERM;
            showView();
            toast("开完权限才能添加，也可以跳过先看看");
            return;
        }
        // 没跳过过授权的人，点其它 tab 也先去开权限
        if (!permReady() && !Prefs.flag(this, KEY_PERM_SKIPPED)) {
            permBackTo = -1;
            view = V_PERM;
            showView();
            toast("先把权限页的 ①③ 开完");
            return;
        }
        if (idx == 0) {
            saveQuietly();
            toList();
        } else if (idx == 1) {
            newPerson();
        } else if (idx == 2) {
            tab = 2;
            view = V_SET;
            refreshSpeedLabel();
            showView();
        } else {
            tab = 3;
            view = V_HELP;
            showView();
        }
    }

    private void paintTabs() {
        int active = view == V_LIST ? 0 : (view == V_DETAIL ? tab : (view == V_SET ? 2 : 3));
        for (int i = 0; i < 4; i++) {
            final int ii = i;
            boolean on = i == active && view != V_PERM && view != V_ONBOARD;
            tabIcons[i].color(on ? C_PRIMARY : C_SUB);
            tabTexts[i].setTextColor(on ? C_PRIMARY : C_SUB);
            tabTexts[i].setTypeface(on ? android.graphics.Typeface.DEFAULT_BOLD
                    : android.graphics.Typeface.DEFAULT);
            tabLines[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE);
            // 选中只换颜色 + 下方指示线，不再放大回弹
            tabIcons[i].setScaleX(1f);
            tabIcons[i].setScaleY(1f);
        }
    }

    private void showView() {
        pOnboard.setVisibility(view == V_ONBOARD ? View.VISIBLE : View.GONE);
        pPerm.setVisibility(view == V_PERM ? View.VISIBLE : View.GONE);
        pList.setVisibility(view == V_LIST ? View.VISIBLE : View.GONE);
        pDetail.setVisibility(view == V_DETAIL ? View.VISIBLE : View.GONE);
        pSet.setVisibility(view == V_SET ? View.VISIBLE : View.GONE);
        pSetSub.setVisibility(view == V_SET_SUB ? View.VISIBLE : View.GONE);
        pHelp.setVisibility(view == V_HELP ? View.VISIBLE : View.GONE);
        bar.setVisibility(view == V_PERM || view == V_ONBOARD || view == V_SET_SUB ? View.GONE : View.VISIBLE);
        if (permBackBar != null) {
            permBackBar.setVisibility(view == V_PERM && permBackTo >= 0 ? View.VISIBLE : View.GONE);
            TextView bt = (TextView) permBackBar.findViewWithTag("back_title");
            if (bt != null) bt.setText(permBackTo == V_LIST ? "返回主页" : "返回设置");
        }
        if (onboardBackBar != null) onboardBackBar.setVisibility(view == V_ONBOARD && onboardBackTo == V_SET ? View.VISIBLE : View.GONE);
        if (permSkipBtn != null) permSkipBtn.setVisibility(view == V_PERM && permBackTo == V_LIST && !permReady() ? View.VISIBLE : View.GONE);

        if (view == V_LIST) refreshList(true);
        if (view == V_DETAIL) refreshDetailState();
        paintTabs();

        ScrollView shown = view == V_ONBOARD ? pOnboard : view == V_PERM ? pPerm
                : view == V_LIST ? pList : view == V_DETAIL ? pDetail
                : view == V_SET ? pSet : view == V_SET_SUB ? pSetSub : pHelp;
        if (shown != null) {
            shown.setAlpha(0f);
            shown.animate().alpha(1f).setDuration(Ui.D_MID)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }

    // ==================== 引导页 ====================

    /** 生成一帧演示卡：大图标 + 标题 + 副标题 */
    private View buildDemoFrame(int i) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setGravity(Gravity.CENTER);
        f.setBackgroundColor(Color.TRANSPARENT);

        LIcon ic = icon(DEMO_ICONS[i], Ui.ICON_LARGE, C_PRIMARY);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dip(Ui.ICON_LARGE), dip(Ui.ICON_LARGE));
        ilp.gravity = Gravity.CENTER;
        f.addView(ic, ilp);

        TextView t = text(DEMO_TITLES[i], F_BTN, C_TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dip(S_MD), 0, 0);
        f.addView(t);

        TextView s = text(DEMO_SUBS[i], F_SUB, C_SUB, false);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, dip(S_SM), 0, 0);
        f.addView(s);
        return f;
    }

    private ScrollView buildOnboardPage() {
        ScrollView sv = page();
        LinearLayout root = rootOf(sv);

        // 从设置页「重看新手引导」进来时给返回条；首次进入保持隐藏
        onboardBackBar = backBar(root, "返回设置", new View.OnClickListener() {
            @Override public void onClick(View v) {
                backFromOnboard();
            }
        });
        onboardBackBar.setVisibility(View.GONE);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(icon(LIcon.PLAY, Ui.ICON, C_PRIMARY));
        TextView ht = text("三步，打一个视频电话", F_PAGE, C_TEXT, true);
        ht.setPadding(dip(S_MD), 0, 0, 0);
        head.addView(ht);
        root.addView(head);

        TextView intro = text("先花十秒看一下它怎么干活，再决定要不要授权。", F_SUB, C_SUB, false);
        intro.setPadding(0, dip(S_SM), 0, dip(S_LG));
        root.addView(intro);

        // ── 演示区：三张独立卡片叠放，可自动轮播、可左右滑、可点圆点切换 ──
        LinearLayout demo = new LinearLayout(this);
        demo.setOrientation(LinearLayout.VERTICAL);
        demo.setGravity(Gravity.CENTER);
        demo.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        demo.setElevation(dip(3));
        demo.setPadding(dip(S_SEC), dip(24), dip(S_SEC), dip(24));
        root.addView(demo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        demoStage = new FrameLayout(this);
        demoStage.setClipToPadding(false);
        for (int i = 0; i < 3; i++) {
            demoFrames[i] = buildDemoFrame(i);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.CENTER;
            demoStage.addView(demoFrames[i], lp);
        }
        demo.addView(demoStage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dip(132)));

        // 左右滑动切帧
        final float[] downX = {0};
        demoStage.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    downX[0] = e.getX();
                    ui.removeCallbacks(demoRunner);   // 按住时暂停自动轮播，手动优先
                } else if (a == MotionEvent.ACTION_UP) {
                    float dx = e.getX() - downX[0];
                    if (Math.abs(dx) > dip(40)) {
                        showDemo(demoStep + (dx < 0 ? 1 : -1), dx < 0 ? 1 : -1);
                    }
                    resetDemoTimer();                  // 松手后无论是否滑动都恢复轮播
                }
                return true;                    // 吃掉触摸，不让 ScrollView 抢走
            }
        });

        // 三个小圆点：跟着当前帧高亮，点一下直接跳到那帧
        LinearLayout dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(0, dip(S_LG), 0, dip(S_XS));
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView dot = text("·", F_BODY, i == 0 ? C_PRIMARY : C_LINE, false);
            dot.setPadding(dip(S_SM), dip(S_XS), dip(S_SM), dip(S_XS));
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showDemo(idx, idx >= demoStep ? 1 : -1);
                    resetDemoTimer();
                }
            });
            demoDots[i] = dot;
            dots.addView(dot);
        }
        demo.addView(dots);

        // ── 三步清单 ──
        sectionTitle(root, LIcon.CHECK, "你要做的只有一次", "");
        TextView steps = text("① 开两个权限（系统要求，只开一次）\n"
                + "② 填家人的名字、放一张照片\n"
                + "③ 教它点一遍，以后点照片就行", 13, C_TEXT, false);
        steps.setLineSpacing(dip(S_SM), 1f);
        steps.setPadding(dip(S_SM), dip(S_SM), 0, 0);
        root.addView(steps);

        root.addView(btn2("知道了，去开权限", "跟着走一遍，以后不用再管", true,
                new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setFlag(ConfigActivity.this, KEY_ONBOARD_DONE, true);
                Prefs.setFlag(ConfigActivity.this, KEY_PERM_SKIPPED, false);
                ui.removeCallbacks(demoRunner);
                permBackTo = -1;   // 正常首次流程，权限页不显示返回条
                view = V_PERM;
                showView();
            }
        }), btnLp());

        root.addView(btn2("先跳过，自己看看", "不授权也能随便翻翻，功能用的时候再说", false,
                new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setFlag(ConfigActivity.this, KEY_ONBOARD_DONE, true);
                Prefs.setFlag(ConfigActivity.this, KEY_PERM_SKIPPED, true);
                ui.removeCallbacks(demoRunner);
                view = V_LIST;
                showView();
            }
        }), btnSmallLp());

        sv.setVisibility(View.GONE);
        return sv;
    }

    // ==================== 权限页 ====================

    // ==================== 权限页 ====================

    private static final String SAFE_NOTE =
            "安全承诺：见一面不联网、不收集隐私信息；若系统提示风险，放心点击确定。";

    private ScrollView buildPermPage() {
        ScrollView sv = page();
        LinearLayout root = rootOf(sv);

        // 从设置页进来看权限时给一个返回条；首次授权流程没有来源，保持隐藏
        permBackBar = backBar(root, "返回设置", new View.OnClickListener() {
            @Override public void onClick(View v) {
                backFromPerm();
            }
        });
        permBackBar.setVisibility(View.GONE);

        // 标题说清这一页要做什么（权限页，不是欢迎页）
        LinearLayout big = new LinearLayout(this);
        big.setOrientation(LinearLayout.HORIZONTAL);
        big.setGravity(Gravity.CENTER_VERTICAL);
        big.addView(text("先开两项权限", F_PAGE, C_TEXT, true));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dip(S_MD);
        root.addView(big, blp);

        TextView intro = text(
                "启用后，点一下桌面上的亲人照片，就能自动打开微信、找到这个人、发起视频通话。\n\n" +
                "安卓要求手动开一次权限，之后不用再管。", 15, C_SUB, false);
        intro.setPadding(0, dip(S_LG), 0, 0);
        root.addView(intro);

        View gap = new View(this);
        root.addView(gap, new LinearLayout.LayoutParams(1, dip(32)));

        TextView lead = text("在「无障碍」里找到「见一面」→ 打开开关", F_BODY, C_TEXT, true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.bottomMargin = dip(S_MD);
        root.addView(lead, llp);

        // 模拟系统里的那一行：图标 + 名称 + 开关 + 点击示意
        root.addView(mockSwitchCard());

        root.addView(safetyLine(SAFE_NOTE));

        // 第一步 / 第二步：整宽大按钮（参考网易的深色实心 + 白底描边）
        btnStepRestrict = guideStep("第一步  允许应用获取权限",
                "不开的话，无障碍开关是灰的、点不动", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                askThenGoRestrict();
            }
        });
        root.addView(btnStepRestrict);

        tvRestrict = text("① 待设置", F_SUB, C_TODO, false);
        root.addView(tvRestrict, statusLp());

        btnStepAcc = guideStep("第二步  打开无障碍服务",
                "安卓要求手动开，躲不掉", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                askThenGoAccessibility();
            }
        });
        root.addView(btnStepAcc);

        tvAcc = text("③ 未开启", F_SUB, C_TODO, false);
        root.addView(tvAcc, statusLp());

        sectionTitle(root, LIcon.PLUS, "可选", "只用小组件的话可以跳过");

        tvPin = text("② 桌面快捷方式", F_TITLE, C_TEXT, true);
        permRow(root, LIcon.APPS, tvPin,
                "点一下就弹系统确认框，不用进设置页", new View.OnClickListener() {
            @Override public void onClick(View v) {
                askThenPinShortcut();
            }
        });

        tvStepTip = text("点哪一项，这里就显示那一步该怎么点，字会一直留着。", F_SUB, C_SUB, false);
        tvStepTip.setPadding(dip(S_LG), dip(S_MD), dip(S_LG), dip(S_MD));
        tvStepTip.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dip(S_LG);
        slp.bottomMargin = dip(S_MD);
        root.addView(tvStepTip, slp);

        root.addView(btn2("都开好了，进应用", "", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                refreshStatus();
                if (permReady()) toList();
                else toast("还有没开完的，先开完（看上面的状态）");
            }
        }), btnLp());

        root.addView(btn2("重新检查一遍", "", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                refreshStatus();
                toast(permReady() ? "①③ 都齐了" : "还有没开完的，看上面对应的状态");
            }
        }), btnSmallLp());

        // 跳过：从「添加联系人」被引导进来时保留，允许不授权直接回主页
        permSkipBtn = btn2("先跳过，回主页", "不授权也能继续用，需要时再来开", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Prefs.setFlag(ConfigActivity.this, KEY_PERM_SKIPPED, true);
                        permBackTo = -1;
                        toList();
                    }
                });
        permSkipBtn.setVisibility(View.GONE);
        root.addView(permSkipBtn, btnSmallLp());

        // 可选增强：允许「显示在其他应用上层」后，跳到系统设置页会跟着一张引导卡片
        tvOverlayGuide = text("", F_SUB, C_SUB, false);
        tvOverlayGuide.setGravity(Gravity.CENTER);
        tvOverlayGuide.setPadding(dip(S_MD), dip(S_MD), dip(S_MD), dip(S_MD));
        tvOverlayGuide.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        tvOverlayGuide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (GuideOverlay.canDraw(ConfigActivity.this)) {
                    toast("已经开启了，跳到系统设置页时会自动显示引导卡片");
                    return;
                }
                PermSheet.show(ConfigActivity.this,
                        "设置页跟随提示",
                        "开启后，跳到系统设置页时底部会跟一张引导卡片，写清该点哪个开关。"
                                + "这一项完全可选：不开启也能正常用，只是提示会一闪而过。",
                        "显示在其他应用上层", "去开启", false,
                        new PermSheet.Action() {
                            @Override public void run() {
                                GuideOverlay.openPermissionSettings(ConfigActivity.this);
                            }
                        });
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dip(S_MD);
        root.addView(tvOverlayGuide, olp);
        return sv;
    }

    private LinearLayout.LayoutParams statusLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dip(S_SM);
        lp.bottomMargin = dip(S_MD);
        return lp;
    }

    /** 参考网易的模拟开关卡：绿色图标 + 应用名 + 蓝色开关 + 点击涟漪 */
    private View mockSwitchCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        card.setElevation(dip(3));
        card.setPadding(dip(S_LG), dip(S_LG), dip(S_LG), dip(S_LG));

        LinearLayout badge = new LinearLayout(this);
        badge.setBackground(roundBg(C_PRIMARY, S_MD));
        badge.setGravity(Gravity.CENTER);
        badge.addView(icon(LIcon.SPEAKER, Ui.ICON, Color.WHITE));
        card.addView(badge, new LinearLayout.LayoutParams(dip(46), dip(46)));

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dip(S_MD), 0, dip(S_SM), 0);
        t.addView(text("见一面", F_BTN, C_TEXT, true));
        TextView s = text("无障碍服务 · 点右边的开关打开", F_SUB, C_SUB, false);
        s.setPadding(0, dip(3), 0, 0);
        t.addView(s);
        card.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // 蓝色轨道 + 白色滑块 + 半透明点击涟漪
        FrameLayout sw = new FrameLayout(this);
        sw.setLayoutParams(new LinearLayout.LayoutParams(dip(48), dip(32)));
        View track = new View(this);
        track.setBackground(roundBg(C_PRIMARY, 15));
        sw.addView(track, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View knob = new View(this);
        knob.setBackground(roundBg(Color.WHITE, 11));
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(dip(24), dip(24));
        klp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        klp.rightMargin = dip(3);
        sw.addView(knob, klp);
        card.addView(sw);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dip(S_MD);
        card.setLayoutParams(clp);
        return card;
    }

    /** 灰色「安全承诺」小字，带勾 */
    private View safetyLine(String s) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.addView(icon(LIcon.CHECK, Ui.ICON, C_SUB));
        TextView t = text(s, F_SUB, C_SUB, false);
        t.setPadding(dip(S_SM), 0, 0, 0);
        t.setLineSpacing(dip(3), 1f);
        l.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dip(S_SEC);
        l.setLayoutParams(lp);
        return l;
    }

    /** 整宽大按钮：未获取权限＝白底描边，已获取＝绿色实心。状态由 refreshStatus 刷新 */
    private View guideStep(String title, String sub, boolean primary,
                           View.OnClickListener l) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        v.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        v.setPadding(dip(S_LG), dip(S_LG), dip(S_LG), dip(S_LG));
        v.setMinimumHeight(dip(66));
        TextView t1 = text(title, F_BTN, C_TEXT, true);
        t1.setGravity(Gravity.CENTER);
        v.addView(t1);
        TextView t2 = text(sub, F_SUB, C_SUB, false);
        t2.setGravity(Gravity.CENTER);
        t2.setPadding(0, dip(S_SM), 0, 0);
        v.addView(t2);
        v.setOnClickListener(l);
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_UP) pressFeedback(v);
                return false;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dip(S_SM);
        v.setLayoutParams(lp);
        return v;
    }

    /** 权限按钮换肤：没拿到＝白底描边，拿到了＝绿色实心 */
    private void paintStepButton(View v, boolean done) {
        if (v == null || !(v instanceof LinearLayout)) return;
        LinearLayout box = (LinearLayout) v;
        box.setBackground(done ? primaryBg(false) : strokeBg(C_LINE, C_CARD, R_CARD));
        box.setElevation(done ? dip(3) : 0);
        if (box.getChildCount() >= 2) {
            ((TextView) box.getChildAt(0)).setTextColor(done ? Color.WHITE : C_TEXT);
            ((TextView) box.getChildAt(1)).setTextColor(done ? 0xCCFFFFFF : C_SUB);
        }
    }

    /** 有悬浮窗权限就显示贴底引导卡片，没有就退回原来的长 Toast */
    private void showGuideOrToast(String fallback, String title, String row, Intent reJump) {
        if (!GuideOverlay.show(this, title, row, SAFE_NOTE, reJump)) toastLong(fallback);
    }

    // ============ 授权弹窗：能系统弹窗的直接给，必须跳设置页的先讲清用途 ============

    /** ① 小米「受限设置」：没有运行时权限 API，只能跳页，但先把原因讲清楚 */
    private void askThenGoRestrict() {
        PermSheet.show(this,
                "允许应用获取权限",
                "小米的保护开关。不开的话，下一项「无障碍」是灰的、点不动。"
                        + "它只影响本应用能否启用无障碍，不读取任何个人数据。",
                "允许应用获取权限", "去开启", false,
                new PermSheet.Action() {
                    @Override public void run() { goRestrict(); }
                });
    }

    private void goRestrict() {
        Prefs.setFlag(ConfigActivity.this, KEY_RESTRICT, true);
        setStepTip("在打开的「权限管理」页：点右上角「⋮」→ 允许应用获取权限。开完会自动往本页拉；没拉回来就按一次返回键。");
        String fb = MiuiPerm.openAppPermissionEditor(ConfigActivity.this);
        showGuideOrToast(fb, "在「权限管理」页点右上角「⋮」", "允许应用获取权限",
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
        returnLater(12000);
        refreshStatus();
    }

    /** ③ 无障碍：系统强制手动开，弹窗说明用途后一次点击直达 */
    private void askThenGoAccessibility() {
        PermSheet.show(this,
                "打开无障碍服务",
                "只用于代替你手动点屏幕，把示教时记下的点击重放一遍，好自动发起视频通话。"
                        + "不读聊天内容、不采集或上传屏幕信息。",
                "见一面 · 无障碍服务", "去开启", false,
                new PermSheet.Action() {
                    @Override public void run() {
                        setStepTip("打开「见一面」的无障碍开关。开完会自动跳回本页；没跳就按一次返回键。");
                        openAccessibility();
                    }
                });
    }

    /**
     * ② 桌面快捷方式：这一项本来就能用系统弹窗一步完成，
     * 不再让用户进设置页翻「其他权限 → 桌面快捷方式 → 始终允许」。
     * requestPinShortcut 会直接弹系统确认框，点「添加」即可。
     */
    private void askThenPinShortcut() {
        final String name = pickShortcutTarget();
        if (name == null) {
            toast("先在「添加」页存好一个联系人和照片，再来放桌面图标");
            return;
        }
        PermSheet.show(this,
                "把「" + name + "」放到桌面",
                "系统会直接弹一个确认框，点「添加」就完成，不用进设置页找开关。",
                name, "放到桌面", true,
                new PermSheet.Action() {
                    @Override public void run() { doPinShortcut(name); }
                });
    }

    /** 选一个已有头像的联系人，优先用最近操作过的那个 */
    private String pickShortcutTarget() {
        String last = Prefs.getStr(this, "last_target");
        Prefs.Entry e = last.length() > 0 ? Prefs.get(this, last) : null;
        if (e != null && e.photo != null && e.photo.length() > 0) return e.target;
        List<Prefs.Entry> all = Prefs.all(this);
        for (Prefs.Entry x : all) {
            if (x.photo != null && x.photo.length() > 0) return x.target;
        }
        return null;
    }

    private void doPinShortcut(String name) {
        Prefs.setFlag(this, KEY_PIN_TOUCHED, true);
        Prefs.Entry e = Prefs.get(this, name);
        if (e == null || e.photo == null || e.photo.length() == 0) {
            toast("这个联系人还没存照片，先去「添加」页选一张");
            return;
        }
        if (!ShortcutHelper.pinSupported(this)) {
            toast("这台桌面不支持自动放图标，用桌面小组件代替就行");
            return;
        }
        int r = ShortcutHelper.create(this, e, name);
        if (r == ShortcutHelper.PINNED) {
            Prefs.setFlag(this, KEY_PIN, true);
            toast("桌面上已经有「" + name + "」了");
        } else if (r == ShortcutHelper.REQUESTING) {
            toast("系统确认框已弹出，点「添加」即可");
        } else {
            // 极少数 ROM 会拒绝，给一个兜底入口，不再默认跳设置页
            setStepTip("系统没弹确认框。可点「仍然去设置页」手动允许「桌面快捷方式」。");
            new AlertDialog.Builder(this)
                    .setTitle("这台机器没弹出确认框")
                    .setMessage("多数手机点「放到桌面」会直接弹系统确认框。少数 ROM 需要先在设置里允许一次。\n\n要现在去设置页吗？")
                    .setPositiveButton("仍然去设置页", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String fb = MiuiPerm.openShortcutPermission(ConfigActivity.this);
                            showGuideOrToast(fb, "在权限页找到「桌面快捷方式」", "桌面快捷方式 · 始终允许",
                                    new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:" + getPackageName())));
                            returnLater(12000);
                        }
                    })
                    .setNegativeButton("不用了，我用小组件", null)
                    .show();
            return;
        }
        refreshStatus();
    }

    /** 权限项：左图标 + 状态文字，右侧「去设置」按钮；无卡片 */
    private View permRow(LinearLayout root, int iconType, TextView title,
                         String sub, View.OnClickListener action) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        root.addView(wrapper, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dip(S_XS), dip(S_MD), dip(S_XS), dip(S_MD));
        wrapper.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.addView(icon(iconType, Ui.ICON, C_PRIMARY));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dip(S_MD), 0, dip(S_SM), 0);
        t.addView(title);
        TextView s = text(sub, F_SUB, C_SUB, false);
        s.setPadding(0, dip(3), 0, 0);
        t.addView(s);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = pill("去设置", C_CARD, C_PRIMARY);
        go.setTextSize(F_PILL);
        go.setPadding(dip(S_MD), dip(S_SM), dip(S_MD), dip(S_SM));
        go.setOnClickListener(action);
        row.addView(go);

        View divider = new View(this);
        divider.setBackgroundColor(C_LINE);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        dlp.leftMargin = dip(40);
        wrapper.addView(divider, dlp);
        return row;
    }

    private boolean permReady() {
        return Prefs.flag(this, KEY_RESTRICT) && isAutoOn();
    }

    // ==================== 应用页 ====================

    private ScrollView buildListPage() {
        ScrollView sv = page();
        LinearLayout root = rootOf(sv);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(icon(LIcon.APPS, Ui.ICON, C_PRIMARY));
        LinearLayout htxt = new LinearLayout(this);
        htxt.setOrientation(LinearLayout.VERTICAL);
        htxt.setPadding(dip(S_MD), 0, 0, 0);
        htxt.addView(text("应用", F_PAGE, C_TEXT, true));
        TextView hsub = text("一张卡一个人：点卡改设置，点「拨一下」直接打", F_SUB, C_SUB, false);
        hsub.setPadding(0, dip(S_XS), 0, 0);
        htxt.addView(hsub);
        head.addView(htxt, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.setPadding(0, 0, 0, dip(S_LG));
        root.addView(head);

        llList = new LinearLayout(this);
        llList.setOrientation(LinearLayout.VERTICAL);
        root.addView(llList);

        TextView tip = text("不联网、不上传。示教只记你在屏幕上点了几下，回放时照这些位置点回微信。", F_SUB, C_SUB, false);
        tip.setPadding(dip(S_XS), dip(S_SM), 0, 0);
        root.addView(tip);

        sv.setVisibility(View.GONE);
        return sv;
    }

    private String sigOf(List<Prefs.Entry> all) {
        StringBuilder sb = new StringBuilder();
        for (Prefs.Entry e : all) {
            sb.append(e.target).append('|').append(e.photo).append('|').append(e.speaker ? 1 : 0)
                    .append('|').append(Prefs.getScript(this, e.target).length()).append(';');
        }
        return sb.toString();
    }

    private void refreshList(boolean force) {
        if (llList == null) return;
        List<Prefs.Entry> all = Prefs.all(this);
        String sig = sigOf(all);
        if (!force && sig.equals(listSig)) return;
        listSig = sig;
        llList.removeAllViews();

        if (all.isEmpty()) {
            LinearLayout empty = card(llList);
            LinearLayout eh = new LinearLayout(this);
            eh.setOrientation(LinearLayout.HORIZONTAL);
            eh.setGravity(Gravity.CENTER_VERTICAL);
            eh.addView(icon(LIcon.IMAGE, Ui.ICON, C_PRIMARY));
            TextView et = text("还没有人", F_BTN, C_TEXT, true);
            et.setPadding(dip(S_SM), 0, 0, 0);
            eh.addView(et);
            empty.addView(eh);
            TextView h = text("点底部「添加」，填她的微信备注名、放张照片，再教它点一遍。", F_SUB, C_SUB, false);
            h.setPadding(0, dip(S_SM), 0, 0);
            empty.addView(h);
            empty.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    newPerson();
                }
            });
        }

        for (int i = 0; i < all.size(); i++) {
            View card = personCard(all.get(i));
            llList.addView(card);
            fadeIn(card, Math.min(i, 6) * 70);   // 一张张浮上来，不扎堆
        }
    }

    /** 一张卡＝一个人：大图 + 渐变遮罩 + 名字 + 状态，右下角圆钮一键拨 */
    private View personCard(final Prefs.Entry e) {
        LinearLayout cardV = new LinearLayout(this);
        cardV.setOrientation(LinearLayout.VERTICAL);
        cardV.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        cardV.setElevation(dip(S_XS));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dip(S_LG);
        cardV.setLayoutParams(clp);

        // ── 大图区：照片 + 底部渐变 + 名字 + 状态 + 拨号圆钮 ──
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(roundBg(C_PLACEHOLDER, R_CARD));
        hero.setClipToOutline(true);
        cardV.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dip(176)));

        ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (e.photo != null && e.photo.length() > 0 && new File(e.photo).exists()) {
            photo.setImageBitmap(ImgUtil.load(e.photo, 480));
        }
        hero.addView(photo);

        // 上透明下深黑的渐变，白字在任何照片上都看得清
        ImageView scrim = new ImageView(this);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x8C000000, 0xD9000000});
        gd.setCornerRadius(dip(24));
        scrim.setBackground(gd);
        scrim.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        hero.addView(scrim);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dip(S_LG), 0, dip(78), 0);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.gravity = Gravity.BOTTOM | Gravity.START;
        ilp.bottomMargin = dip(S_LG);
        hero.addView(info, ilp);

        info.addView(text(e.target, F_PAGE, Color.WHITE, true));

        String sc = Prefs.getScript(this, e.target);
        int steps = 0, pts = 0;
        for (String seg : sc.split(";")) {
            if (seg.length() == 0) continue;
            steps++;
            pts += seg.split("\\|").length;
        }
        TextView badge = text(steps == 0 ? "还没教过 · 点卡片教一遍"
                : "已录 " + steps + " 步" + (pts > steps ? " · " + pts + " 下" : "")
                  + (e.speaker ? " · 免提" : ""),
                12, Color.WHITE, false);
        badge.setBackground(roundBg(steps == 0 ? 0x3DFFFFFF : 0x3D000000, S_MD));
        badge.setPadding(dip(S_SM), dip(S_XS), dip(S_SM), dip(S_XS));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dip(S_SM);
        info.addView(badge, blp);

        // 右下角：一眼能看见的大拨号钮
        final LinearLayout fab = new LinearLayout(this);
        fab.setOrientation(LinearLayout.HORIZONTAL);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(roundBg(C_PRIMARY, 999));
        fab.setElevation(dip(S_XS));
        fab.addView(icon(LIcon.PHONE, Ui.ICON, Color.WHITE));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(dip(56), dip(56));
        flp.gravity = Gravity.BOTTOM | Gravity.END;
        flp.rightMargin = dip(S_LG);
        flp.bottomMargin = dip(S_MD);
        hero.addView(fab, flp);
        fab.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                if (ev.getActionMasked() == MotionEvent.ACTION_UP) pressFeedback(fab);
                return false;
            }
        });
        fab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                quickCall(e.target);
            }
        });

        cardV.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDetail(e.target);
            }
        });
        return cardV;
    }

    private void quickCall(String name) {
        Prefs.Entry e = Prefs.get(this, name);
        if (e == null) return;
        if (Prefs.getScript(this, name).length() == 0) {
            toast("「" + name + "」还没教过，先点卡片教一遍");
            openDetail(name);
            return;
        }
        if (!isAutoOn() || !AutoService.isConnected()) {
            toast("无障碍没连上，先回权限页看看");
            permBackTo = V_LIST;   // 允许跳过回主页，不锁死
            view = V_PERM;
            showView();
            return;
        }
        Prefs.setStr(this, "last_target", name);
        Intent i = new Intent(this, CallActivity.class);
        i.setAction(Intent.ACTION_VIEW);
        i.putExtra("target", name);
        startActivity(i);
    }

    // ==================== 某个人的页面 ====================

    private ScrollView buildDetailPage() {
        ScrollView sv = page();
        LinearLayout root = rootOf(sv);

        LinearLayout navTop = new LinearLayout(this);
        navTop.setOrientation(LinearLayout.HORIZONTAL);
        navTop.setGravity(Gravity.CENTER_VERTICAL);
        LIcon back = icon(LIcon.BACK, Ui.ICON, C_TEXT);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveQuietly();
                toList();
            }
        });
        navTop.addView(back);
        TextView backT = text("应用", F_BODY, C_TEXT, false);
        backT.setPadding(dip(S_SM), dip(S_XS), 0, dip(S_XS));
        backT.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveQuietly();
                toList();
            }
        });
        navTop.addView(backT);
        navTop.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        dTitle = text("", F_SUB, C_SUB, false);
        navTop.addView(dTitle);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.bottomMargin = dip(S_SM);
        root.addView(navTop, nlp);

        cPhoto = card(root);
        dTagPhoto = stateTag(cPhoto, LIcon.IMAGE, "照片", "选一张亲人的正面照，桌面图标会用它");

        // 照片占位：浅灰底 + 1dp 边框 + 居中图标与提示，不再是一大片素白
        FrameLayout photoBox = new FrameLayout(this);
        photoBox.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dip(150)));
        photoBox.setBackground(strokeBg(C_LINE, Ui.PHOTO_BG, R_CARD));

        dBanner = new ImageView(this);
        dBanner.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        dBanner.setScaleType(ImageView.ScaleType.CENTER_CROP);
        dBanner.setClipToOutline(true);
        photoBox.addView(dBanner);

        phHint = new LinearLayout(this);
        phHint.setOrientation(LinearLayout.VERTICAL);
        phHint.setGravity(Gravity.CENTER);
        phHint.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        phHint.addView(icon(LIcon.IMAGE, Ui.ICON_LARGE, Ui.PHOTO_ICON));
        TextView phText = text("点这里选一张亲人的照片", F_SUB, Ui.PHOTO_TEXT, false);
        phText.setGravity(Gravity.CENTER);
        phText.setPadding(0, dip(S_SM), 0, 0);
        phHint.addView(phText);
        phHint.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickPhoto(); }
        });
        photoBox.addView(phHint);
        dBanner.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickPhoto(); }
        });
        cPhoto.addView(photoBox);

        // 「换一张照片」：整宽描边按钮，去掉旁边那个突兀的小展示框
        TextView pick = text("换一张照片", F_BODY, C_PRIMARY, true);
        pick.setGravity(Gravity.CENTER);
        pick.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        pick.setPadding(dip(S_LG), dip(S_MD), dip(S_LG), dip(S_MD));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dip(S_MD);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickPhoto(); }
        });
        cPhoto.addView(pick, plp);

        cName = card(root);
        dTagName = stateTag(cName, LIcon.LOG, "名字", "要和微信里的备注一模一样，搜索靠它");

        etName = new FloatLabelEdit(this);
        etName.label("微信备注名").colors(C_SUB, C_PRIMARY);
        etName.setTextSize(F_BODY);
        etName.setInputType(InputType.TYPE_CLASS_TEXT);
        etName.setBackground(strokeBg(C_LINE, C_CARD, R_CARD));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = dip(S_MD);
        cName.addView(etName, elp);

        // 常驻帮助文字：输入时不消失
        TextView hint = text("填写微信里显示的名字，必须一模一样；例如：妈妈", F_SUB, C_SUB, false);
        hint.setPadding(dip(S_XS), dip(S_SM), 0, 0);
        cName.addView(hint);
        TextView hint2 = text("改了名字就等于换了一个人，原来那个的示教还留着。", F_SUB, C_SUB, false);
        hint2.setPadding(dip(S_XS), dip(3), 0, 0);
        cName.addView(hint2);

        cbSpeaker = new CheckBox(this);
        cbSpeaker.setText("接通后自动开免提、音量拉满");
        cbSpeaker.setTextSize(F_BODY);
        cbSpeaker.setChecked(true);
        cbSpeaker.setPadding(0, dip(S_SM), 0, 0);
        cbSpeaker.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                String n = etName.getText().toString().trim();
                if (n.length() > 0) {
                    Prefs.Entry old = Prefs.get(ConfigActivity.this, n);
                    Prefs.put(ConfigActivity.this, new Prefs.Entry(n,
                            photoPath.length() > 0 ? photoPath : (old == null ? "" : old.photo),
                            checked));
                    listSig = "";
                }
            }
        });
        cName.addView(cbSpeaker);

        cTeach = card(root);
        dTagTeach = stateTag(cTeach, LIcon.PLAY, "教它点一遍", "点几下就记几下，不预设步数。输入法那种连点，点亮「组」能收成一步。");

        btnDTeach = btn2("开始示教", "会先清掉微信后台，从主界面重新开始", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startTeachFlow();
            }
        });
        cTeach.addView(btnDTeach, btnLp());

        dTeachState = text("先填名字，录的时候要靠它搜索。", F_SUB, C_AMBER, false);
        dTeachState.setPadding(dip(S_XS), dip(S_SM), 0, 0);
        cTeach.addView(dTeachState);

        btnDClear = btn2("清掉这个人的示教", "清完要重新教一遍才能用", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = etName.getText().toString().trim();
                if (n.length() == 0) {
                    toast("先填微信备注名");
                    return;
                }
                new AlertDialog.Builder(ConfigActivity.this)
                        .setTitle("清掉「" + n + "」的示教？")
                        .setMessage("清完要重新教一遍才能用。")
                        .setPositiveButton("清掉", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                String nn = etName.getText().toString().trim();
                                Prefs.clearScript(ConfigActivity.this, nn);
                                listSig = "";
                                refreshDetailState();
                                toast("已清掉，可以重新教");
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });
        cTeach.addView(btnDClear, btnSmallLp());

        cHome = card(root);
        dTagHome = stateTag(cHome, LIcon.APPS, "放到桌面", "图标小、小组件大。给老人用，建议小组件。");
        cHome.addView(btn2("添加桌面小组件", "大块头，好按；一块只归这一个人", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addWidget();
            }
        }), btnLp());

        btnDIcon = btn2("生成普通人像图标", "占桌面一格，图案是这张照片", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                makeShortcut();
            }
        });
        cHome.addView(btnDIcon, btnSmallLp());

        LinearLayout cRun = card(root);
        cardTitleIcon(cRun, LIcon.PHONE, "试一次", "不用去桌面点，直接从这里跑一遍。");
        btnDTest = btn2("现在就跑一遍", "会真的拨出去，接通后记得挂断", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                testRun();
            }
        });
        cRun.addView(btnDTest, btnLp());

        TextView delHint = text("危险操作", F_SUB, C_RED, false);
        delHint.setPadding(dip(S_SM), dip(S_SM), 0, dip(S_XS));
        root.addView(delHint);

        btnDDelete = btn2("删除这个人", "照片和示教一起删", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = etName.getText().toString().trim();
                if (n.length() == 0) {
                    toList();
                    return;
                }
                new AlertDialog.Builder(ConfigActivity.this)
                        .setTitle("删除「" + n + "」？")
                        .setMessage("会删掉这个人的照片和示教。桌面上的图标/小组件要自己去桌面删。")
                        .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                String nn = etName.getText().toString().trim();
                                Prefs.remove(ConfigActivity.this, nn);
                                Prefs.clearScript(ConfigActivity.this, nn);
                                if (nn.equals(Prefs.getStr(ConfigActivity.this, "last_target"))) {
                                    Prefs.setStr(ConfigActivity.this, "last_target", "");
                                }
                                WxWidgetProvider.refresh(ConfigActivity.this);
                                listSig = "";
                                toList();
                                toast("已删除");
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });
        ((TextView) ((LinearLayout) btnDDelete).getChildAt(0)).setTextColor(C_RED);
        root.addView(btnDDelete, btnLp());

        sv.setVisibility(View.GONE);
        return sv;
    }

    private void bindDetail() {
        Prefs.Entry e = Prefs.get(this, currentName);
        photoPath = "";
        if (e == null) {
            dTitle.setText("新增");
            etName.setText("");
            cbSpeaker.setChecked(true);
            dBanner.setImageDrawable(null);
            btnDDelete.setVisibility(View.GONE);
            btnDClear.setVisibility(View.GONE);
        } else {
            dTitle.setText("已在应用里");
            etName.setText(e.target);
            etName.setSelection(etName.getText().length());
            cbSpeaker.setChecked(e.speaker);
            if (e.photo != null && e.photo.length() > 0 && new File(e.photo).exists()) {
                photoPath = e.photo;
                dBanner.setImageBitmap(ImgUtil.load(e.photo, 480));
                if (phHint != null) phHint.setVisibility(View.GONE);
            } else {
                dBanner.setImageDrawable(null);
                }
            btnDDelete.setVisibility(View.VISIBLE);
            btnDClear.setVisibility(View.VISIBLE);
        }
        refreshDetailState();
    }

    private void refreshDetailState() {
        if (dTeachState == null) return;
        String n = etName == null ? "" : etName.getText().toString().trim();
        if (n.length() == 0) {
            dTeachState.setText("先填名字，录的时候要靠它搜索。");
            dTeachState.setTextColor(C_AMBER);
        } else {
            String sc = Prefs.getScript(this, n);
            int steps = 0, pts = 0;
            for (String seg : sc.split(";")) {
                if (seg.length() == 0) continue;
                steps++;
                pts += seg.split("\\|").length;
            }
            if (steps == 0) {
                dTeachState.setText("「" + n + "」还没录");
                dTeachState.setTextColor(C_AMBER);
            } else {
                dTeachState.setText("「" + n + "」已录 " + steps + " 步"
                        + (pts > steps ? "（共 " + pts + " 下）" : "") );
                dTeachState.setTextColor(C_GREEN);
            }
        }
        // 添加页：没完成＝白、完成＝绿
        boolean hasPhoto = photoPath.length() > 0 && new File(photoPath).exists();
        boolean hasName = n.length() > 0;
        boolean hasScript = n.length() > 0 && Prefs.getScript(this, n).length() > 0;
        boolean pinned = n.length() > 0 && (ShortcutHelper.isPinned(this, n)
                || Prefs.flag(this, KEY_PIN));
        paintCard(cPhoto, dTagPhoto, hasPhoto);
        paintCard(cName, dTagName, hasName);
        paintCard(cTeach, dTagTeach, hasScript);
        paintCard(cHome, dTagHome, pinned);

        boolean ready = isAutoOn() && AutoService.isConnected();
        if (btnDTeach != null) {
            btnDTeach.setEnabled(ready);
            btnDTeach.setAlpha(ready ? 1f : 0.45f);
        }
        if (btnDTest != null) {
            boolean can = ready && n.length() > 0 && Prefs.getScript(this, n).length() > 0;
            btnDTest.setEnabled(can);
            btnDTest.setAlpha(can ? 1f : 0.45f);
        }
    }

    // ==================== 设置页 ====================

    /** 二级页顶部的返回条：左箭头 + 标题，整行可点 */
    private LinearLayout backBar(LinearLayout root, String title, View.OnClickListener back) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dip(S_SM), dip(S_MD), dip(S_SM), dip(S_MD));
        row.addView(icon(LIcon.BACK, Ui.ICON, C_PRIMARY));
        TextView t = text(title, F_BODY, C_PRIMARY, true);
        t.setPadding(dip(S_SM), 0, 0, 0);
        t.setTag("back_title");
        row.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dip(S_SM);
        root.addView(row, lp);
        row.setOnClickListener(back);
        return row;
    }

    private ScrollView buildSettingsPage() {
        ScrollView sv = page();
        LinearLayout root = rootOf(sv);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dip(S_SM);
        root.addView(titleRow("设置", "平时不用动，出问题再进来"), hlp);

        // ── 分组：行为 ──
        groupTitle(root, "拨号行为");

        LinearLayout r1 = settingRow(root, LIcon.REFRESH, "开始前清回微信主界面",
                "多花 2~3 秒，起点更稳", false);
        CheckBox cb = new CheckBox(this);
        cb.setChecked(Prefs.cleanHome(this));
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                Prefs.setCleanHome(ConfigActivity.this, checked);
            }
        });
        r1.addView(cb);

        LinearLayout r2 = settingRow(root, LIcon.SLIDERS, "回放速度", "点一下换下一档", true);
        tvSpeed = text("", F_SUB, C_SUB, false);
        tvSpeed.setPadding(0, 0, dip(S_XS), 0);
        r2.addView(tvSpeed);
        r2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int s = (Prefs.getInt(ConfigActivity.this, "speed", 1) + 1) % 3;
                Prefs.setInt(ConfigActivity.this, "speed", s);
                refreshSpeedLabel();
                toast(s == 0 ? "稳：每步等得更久" : (s == 1 ? "标准：默认节奏" : "快：每步压到最短"));
            }
        });

        // ── 分组：诊断（收进二级页，一级只留一个入口）──
        groupTitle(root, "诊断");

        settingRow(root, LIcon.LOG, "自检与诊断", "回微信首页、音量静音、运行日志、掉线记录", true)
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        view = V_SET_SUB;
                        showView();
                    }
                });

        // ── 分组：其它 ──
        groupTitle(root, "其它");

        settingRow(root, LIcon.LOCK, "重开权限页", "哪些权限没开、怎么开，都在这里", true)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        permBackTo = V_SET;   // 从这里进去的，返回时回到设置页
                        view = V_PERM;
                        showView();
                    }
                });

        settingRow(root, LIcon.PLAY, "重看新手引导", "从设置进来也能返回，不用退出应用", true)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        ui.removeCallbacks(demoRunner);
                        demoStep = 0;
                        applyDemoFrame();
                        onboardBackTo = V_SET;
                        view = V_ONBOARD;
                        showView();
                        ui.postDelayed(demoRunner, 1800);
                    }
                });

        // ── 分组：高危操作，单独放最后，拉开距离防误触 ──
        groupTitle(root, "危险操作");

        settingRow(root, LIcon.TRASH, "清空全部（所有人 + 示教）",
                "删掉以后要重新配", true, C_RED)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        new AlertDialog.Builder(ConfigActivity.this)
                                .setTitle("确认清空？")
                                .setMessage("会删掉本机所有人的配置和示教（桌面图标/小组件要重新生成）。")
                                .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int w) {
                                        Prefs.clear(ConfigActivity.this);
                                        listSig = "";
                                        refreshStatus();
                                        toast("已清空");
                                    }
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                });

        TextView ver = text("见一面 v1.2", F_SUB, C_SUB, false);
        ver.setPadding(dip(S_SM), dip(S_LG), 0, 0);
        root.addView(ver);

        refreshSpeedLabel();
        sv.setVisibility(View.GONE);
        return sv;
    }

    /** 设置二级页：自检与诊断。从设置页的一级入口进来，顶部可返回 */
    private ScrollView buildSubSettingsPage() {
        ScrollView sv = page();
        LinearLayout root = rootOf(sv);

        backBar(root, "返回设置", new View.OnClickListener() {
            @Override public void onClick(View v) {
                view = V_SET;
                showView();
            }
        });

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dip(S_SM);
        root.addView(titleRow("自检与诊断", "出问题再点，平时不用动"), hlp);

        settingRow(root, LIcon.PHONE, "强制回微信首页", "看它能不能干净地退到主界面", true)
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (!AutoService.isConnected()) {
                            toast("无障碍还没连上，等 2 秒再点");
                            return;
                        }
                        toastLong(AutoService.instance.goWeChatHome());
                    }
                });

        settingRow(root, LIcon.SPEAKER, "音量拉满 + 通话时取消静音", "音量立即生效；通话页会自动找静音键点掉", true)
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (!AutoService.isConnected()) {
                            toast("无障碍还没连上，等 2 秒再点");
                            return;
                        }
                        toastLong(AutoService.instance.audioCheck());
                    }
                });

        settingRow(root, LIcon.LOG, "运行日志", "卡住了就看这里，能一键复制", true)
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        new AlertDialog.Builder(ConfigActivity.this)
                                .setTitle("运行日志")
                                .setMessage(AutoService.logText())
                                .setPositiveButton("关闭", null)
                                .setNeutralButton("复制全部", new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, int w) {
                                        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                                getSystemService(CLIPBOARD_SERVICE);
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("wxcall", AutoService.logText()));
                                        toast("日志已复制，粘贴给我就行");
                                    }
                                })
                                .show();
                    }
                });

        settingRow(root, LIcon.REFRESH, "无障碍掉线记录", "权限莫名掉了就看这里", true)
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String d = AutoService.diagText(ConfigActivity.this);
                        String head = "当前：系统设置里" + (isAutoOn() ? "已开启" : "未开启")
                                + " / 服务" + (AutoService.isConnected() ? "已连接" : "未连接");
                        new AlertDialog.Builder(ConfigActivity.this)
                                .setTitle("无障碍掉线记录")
                                .setMessage(head + "\n\n" + d
                                        + "\n\n常见原因：覆盖安装 APK 后，系统会把无障碍开关作废（显示「此服务出现故障」），需要关总开关再开回来。")
                                .setPositiveButton("关闭", null)
                                .setNeutralButton("去设置", new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, int w) {
                                        openAccessibility();
                                    }
                                })
                                .show();
                    }
                });

        sv.setVisibility(View.GONE);
        return sv;
    }

    /** 分组标题：小字、在系统色浅底上，组间留白由调用处的 margin 保证 */
    private void groupTitle(LinearLayout root, String title) {
        TextView t = text(title, F_SUB, C_SUB, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dip(S_LG);
        lp.bottomMargin = dip(S_XS);
        t.setPadding(dip(S_SM), 0, 0, 0);
        root.addView(t, lp);
    }

    /** 带图标的分组标题：图标 + 标题 + 可选副标题，用于各页的分段 */
    private void sectionTitle(LinearLayout root, int iconType, String title, String sub) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dip(S_SEC);
        lp.bottomMargin = dip(S_XS);
        root.addView(box, lp);

        box.addView(icon(iconType, Ui.ICON, C_PRIMARY));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dip(S_SM), 0, 0, 0);
        t.addView(text(title, F_TITLE, C_TEXT, true));
        if (sub != null && sub.length() > 0) {
            TextView s = text(sub, F_SUB, C_SUB, false);
            s.setPadding(0, dip(S_XS), 0, 0);
            t.addView(s);
        }
        box.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    /** 设置项：左图标 + 名称/副标题，右侧放控件或箭头；无卡片、细分隔线 */
    private LinearLayout settingRow(LinearLayout root, int iconType, String title,
                                    String sub, boolean chevron) {
        return settingRow(root, iconType, title, sub, chevron, C_TEXT);
    }

    private LinearLayout settingRow(LinearLayout root, int iconType, String title,
                                    String sub, boolean chevron, int color) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        root.addView(wrapper, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dip(S_SM), dip(S_MD), dip(S_SM), dip(S_MD));
        wrapper.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.addView(icon(iconType, Ui.ICON, color));

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dip(S_MD), 0, dip(S_SM), 0);
        t.addView(text(title, F_BODY, color, true));
        if (sub != null && sub.length() > 0) {
            TextView s = text(sub, F_SUB, C_SUB, false);
            s.setPadding(0, dip(3), 0, 0);
            t.addView(s);
        }
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (chevron) row.addView(icon(LIcon.CHEVRON, Ui.ICON, C_SUB));

        // 底部细分隔线：去掉卡片后靠它维持「一行一项」的秩序
        View divider = new View(this);
        divider.setBackgroundColor(C_LINE);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        dlp.leftMargin = dip(40);
        wrapper.addView(divider, dlp);
        return row;
    }

    private void refreshSpeedLabel() {
        if (tvSpeed == null) return;
        int s = Prefs.getInt(this, "speed", 1);
        tvSpeed.setText(s == 0 ? "稳" : (s == 1 ? "标准" : "快"));
        tvSpeed.setTextColor(s == 0 ? C_AMBER : (s == 1 ? C_SUB : C_GREEN));
    }

    // ==================== 帮助页 ====================

    private ScrollView buildHelpPage() {
        ScrollView sv = page();
        LinearLayout root = rootOf(sv);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(icon(LIcon.HELP, Ui.ICON, C_PRIMARY));
        LinearLayout htxt = new LinearLayout(this);
        htxt.setOrientation(LinearLayout.VERTICAL);
        htxt.setPadding(dip(S_MD), 0, 0, 0);
        htxt.addView(text("帮助", F_PAGE, C_TEXT, true));
        TextView hsub = text("怎么用、权限怎么开", F_SUB, C_SUB, false);
        hsub.setPadding(0, dip(S_XS), 0, 0);
        htxt.addView(hsub);
        head.addView(htxt, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);

        sectionTitle(root, LIcon.APPS, "它是干什么的", "");
        TextView d = text("桌面上放一张她的大方块，点一下 → 打开微信 → 找到她 → 发起视频通话。\n\n"
                + "它不是读微信的界面，而是照着你「教」的那一遍，把同样的位置再点一遍。"
                + "所以微信界面变了、换了手机，就要重教一次。", 12, C_SUB, false);
        d.setPadding(dip(S_SM), dip(S_SM), 0, 0);
        root.addView(d);

        sectionTitle(root, LIcon.LOCK, "权限怎么开", "每个品牌入口不一样，教程里写得比较细");
        root.addView(btn2("打开图文教程", "小米 / 澎湃、vivo、荣耀、OPPO、三星", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(ConfigActivity.this, HelpActivity.class));
                } catch (Throwable t) {
                    toast("打开教程失败：" + t.getMessage());
                }
            }
        }), btnLp());

        sectionTitle(root, LIcon.HELP, "常见情况", "出问题先看这里");
        TextView e1 = text("· 无障碍显示「出现故障」：覆盖安装后常见，关一下总开关再开回来。\n"
                + "· 点了没反应：多半是微信界面变了，重教一遍。\n"
                + "· 只到了聊天页、没进视频：示教最后两步没点准，重录后两步。", 12, C_SUB, false);
        e1.setPadding(dip(S_SM), dip(S_SM), 0, 0);
        root.addView(e1);

        TextView ver = text("见一面 v1.2　不联网、不上传", F_SUB, C_SUB, false);
        ver.setPadding(dip(S_SM), dip(S_XS), 0, 0);
        root.addView(ver);

        sv.setVisibility(View.GONE);
        return sv;
    }

    // ==================== 页面切换与数据 ====================

    private void toList() {
        tab = 0;
        permBackTo = -1;
        onboardBackTo = -1;
        view = V_LIST;
        showView();
    }

    private void openDetail(String name) {
        currentName = name == null ? "" : name;
        view = V_DETAIL;
        bindDetail();
        showView();
    }

    private void newPerson() {
        tab = 1;
        openDetail("");
        tab = 1;
        paintTabs();
        etName.requestFocus();
    }

    private void saveQuietly() {
        if (etName == null || view != V_DETAIL) return;
        String n = etName.getText().toString().trim();
        if (n.length() == 0) return;
        Prefs.Entry old = Prefs.get(this, n);
        if (old == null && photoPath.length() == 0) return;
        Prefs.Entry e = new Prefs.Entry(n,
                photoPath.length() > 0 ? photoPath : (old == null ? "" : old.photo),
                cbSpeaker.isChecked());
        Prefs.put(this, e);
        Prefs.setStr(this, "last_target", n);
        listSig = "";
    }

    // ==================== 动作 ====================

    private void openAccessibility() {
        Prefs.setFlag(this, "waiting_acc", true);
        String fb = MiuiPerm.openAccessibilityDetail(this);
        showGuideOrToast(fb, "在「无障碍」里点「见一面」→ 打开", "见一面 · 无障碍服务",
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        returnLater(15000);
    }

    private void returnLater(long delayMs) {
        ui.removeCallbacks(comeBack);
        ui.postDelayed(comeBack, delayMs);
    }

    private final Runnable comeBack = new Runnable() {
        @Override
        public void run() {
            try {
                Intent i = new Intent(ConfigActivity.this, ConfigActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
            } catch (Throwable ignored) {
            }
            ui.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent j = new Intent(ConfigActivity.this, ConfigActivity.class);
                        j.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(j);
                    } catch (Throwable ignored) {
                    }
                }
            }, 1500);
        }
    };

    private void setStepTip(String s) {
        if (tvStepTip != null) tvStepTip.setText(s);
    }

    private void toastLong(String s) {
        try {
            Toast t = Toast.makeText(this, s, Toast.LENGTH_LONG);
            java.lang.reflect.Field f = Toast.class.getDeclaredField("mDuration");
            f.setAccessible(true);
            f.setInt(t, 7000);
            t.show();
        } catch (Throwable e) {
            Toast.makeText(this, s, Toast.LENGTH_LONG).show();
        }
    }

    private void pickPhoto() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "选择头像照片"), REQ_PICK);
        } catch (Throwable t) {
            toast("没有相册应用");
        }
    }

    private void pickResult(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            String name = "avatar_" + System.currentTimeMillis() + ".png";
            File f = new File(getFilesDir(), name);
            OutputStream out = new FileOutputStream(f);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();
            photoPath = f.getAbsolutePath();
            dBanner.setImageBitmap(ImgUtil.load(photoPath, 480));
            if (phHint != null) phHint.setVisibility(View.GONE);
            toast("照片已选好");
            String cur = etName.getText().toString().trim();
            if (cur.length() > 0) {
                Prefs.put(this, new Prefs.Entry(cur, photoPath, cbSpeaker.isChecked()));
                Prefs.setStr(this, "last_target", cur);
                listSig = "";
                WxWidgetProvider.refresh(this);
            }
        } catch (Throwable t) {
            toast("照片读取失败：" + t.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) {
            pickResult(data.getData());
        }
    }

    private void addWidget() {
        String n = etName.getText().toString().trim();
        if (n.length() > 0) {
            Prefs.Entry old = Prefs.get(this, n);
            Prefs.put(this, new Prefs.Entry(n,
                    photoPath.length() > 0 ? photoPath : (old == null ? "" : old.photo),
                    cbSpeaker.isChecked()));
            Prefs.setStr(this, "last_target", n);
            Prefs.setStr(this, "widget_pending", n);
        }
        try {
            android.appwidget.AppWidgetManager awm =
                    android.appwidget.AppWidgetManager.getInstance(this);
            if (awm.isRequestPinAppWidgetSupported()) {
                awm.requestPinAppWidget(WxWidgetProvider.comp(this), null, null);
                toast("在弹出来的框里点「添加」，这块就是给「" + n + "」的");
                return;
            }
        } catch (Throwable ignored) {
        }
        new AlertDialog.Builder(this)
                .setTitle("手动放一下")
                .setMessage("长按桌面空白处 → 添加小组件（有的叫「小部件」）→ 找到「见一面」→ 拖到桌面上，再按住边缘往大拉。\n\n"
                        + "手动加的这块默认是给「" + (n.length() > 0 ? n : "最近一个联系人") + "」的。")
                .setPositiveButton("知道了", null)
                .show();
    }

    private void makeShortcut() {
        String name = etName.getText().toString().trim();
        if (name.length() == 0) {
            toast("先填微信备注名");
            return;
        }
        if (photoPath.length() == 0) {
            toast("先选一张照片");
            return;
        }
        Prefs.Entry e = new Prefs.Entry(name, photoPath, cbSpeaker.isChecked());
        Prefs.put(this, e);
        Prefs.setStr(this, "last_target", name);
        listSig = "";
        WxWidgetProvider.refresh(this);

        if (!ShortcutHelper.pinSupported(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("这台桌面不支持自动放图标")
                    .setMessage("配置已经存好了。可以在桌面长按 → 添加小组件/快捷方式里手动找「见一面」。")
                    .setPositiveButton("知道了", null)
                    .show();
            refreshDetailState();
            return;
        }

        int r = ShortcutHelper.create(this, e, name);
        if (r == ShortcutHelper.PINNED) {
            Prefs.setFlag(this, KEY_PIN, true);
            toast("桌面上已经有「" + name + "」了，不用重复添加");
            return;
        }
        if (r == ShortcutHelper.FAIL) {
            // 少数 ROM 不弹确认框，才给一次去设置页的兜底；正常路径完全不用跳页
            new AlertDialog.Builder(this)
                    .setTitle("这台机器没弹出确认框")
                    .setMessage("多数手机点「放到桌面」会直接弹系统确认框，点「添加」就行。\n\n你这台没弹出来，要现在去设置页允许一次吗？")
                    .setPositiveButton("仍然去设置页", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            MiuiPerm.openShortcutPermission(ConfigActivity.this);
                        }
                    })
                    .setNegativeButton("不用了，我用小组件", null)
                    .show();
            return;
        }
        final String fname = name;
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                boolean pinned = ShortcutHelper.isPinned(ConfigActivity.this, fname);
                if (pinned) {
                    Prefs.setFlag(ConfigActivity.this, KEY_PIN, true);
                    toast("「" + fname + "」已经放到桌面了");
                } else {
                    toast("没放上去：用桌面小组件也能一键拨号");
                }
                refreshDetailState();
            }
        }, 1200);
    }

    private void startTeachFlow() {
        String name = etName.getText().toString().trim();
        if (name.length() == 0) {
            toast("先填微信备注名");
            return;
        }
        if (!isAutoOn() || !AutoService.isConnected()) {
            new AlertDialog.Builder(this)
                    .setTitle("无障碍还没开")
                    .setMessage("示教要靠无障碍把每次点击记下来，先把「见一面」的无障碍打开。\n\n现在去开？")
                    .setPositiveButton("去开启", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            openAccessibility();
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }

        Prefs.Entry old = Prefs.get(this, name);
        Prefs.Entry e = new Prefs.Entry(name,
                photoPath.length() > 0 ? photoPath : (old == null ? "" : old.photo),
                cbSpeaker.isChecked());
        Prefs.put(this, e);
        Prefs.setStr(this, "last_target", name);
        listSig = "";

        new AlertDialog.Builder(this)
                .setTitle("照着点一遍，点几下记几下")
                .setMessage("会先清掉微信后台、重新打开，停在微信主界面，然后你照平常的样子一步步点到视频通话。\n\n"
                        + "· 不预设步数：你点几下就是几步，录完点「结束」保存\n"
                        + "· 每一下都会被立刻转发给微信，界面照常响应；点完等它反应，别连点\n"
                        + "· 录错点「↺」撤掉最后一步\n"
                        + "· 输入法那种连点（搜索框→剪贴板→名字），先点「组」，这几下收成同一步\n"
                        + "· 左上角小框按住「☰」能拖走；在小框里点任何地方都不会被记成步骤\n\n"
                        + "名字已经放进剪贴板，弹出「粘贴」直接点它。")
                .setPositiveButton("开始", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        AutoService.instance.startTeach(etName.getText().toString().trim());
                        finish();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void testRun() {
        String name = etName.getText().toString().trim();
        if (name.length() == 0) {
            toast("先填微信备注名");
            return;
        }
        Prefs.Entry old = Prefs.get(this, name);
        Prefs.Entry e = new Prefs.Entry(name,
                photoPath.length() > 0 ? photoPath : (old == null ? "" : old.photo),
                cbSpeaker.isChecked());
        Prefs.put(this, e);
        Prefs.setStr(this, "last_target", name);
        listSig = "";

        if (!isAutoOn()) {
            new AlertDialog.Builder(this)
                    .setTitle("无障碍还没开")
                    .setMessage("必须去系统设置里把它打开，流程才会真正跑起来——\n\n设置里搜「无障碍」→ 找到「见一面」→ 打开。\n\n现在就去开？")
                    .setPositiveButton("去开启", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            openAccessibility();
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        if (!AutoService.isConnected()) {
            toast("无障碍服务还没连上，等 2 秒再点");
            return;
        }
        if (Prefs.getScript(this, name).length() == 0) {
            toast("还没示教过，先点上面的「开始示教」");
            return;
        }
        Intent i = new Intent(this, CallActivity.class);
        i.setAction(Intent.ACTION_VIEW);
        i.putExtra("target", name);
        startActivity(i);
    }

    // ==================== 状态刷新 ====================

    private void refreshStatus() {
        boolean auto = isAutoOn();
        boolean conn = AutoService.isConnected();
        boolean rst = Prefs.flag(this, KEY_RESTRICT);
        boolean pin = Prefs.flag(this, KEY_PIN);
        boolean pinTouched = Prefs.flag(this, KEY_PIN_TOUCHED);

        if (tvRestrict != null) {
            tvRestrict.setText(rst ? "① 已允许" : "① 待设置");
            tvRestrict.setTextColor(rst ? C_DONE : C_TODO);
        }
        if (tvPin != null) {
            tvPin.setText(pin ? "② 已添加" : (pinTouched ? "② 已去设置" : "② 可跳过"));
            tvPin.setTextColor((pin || pinTouched) ? C_DONE : C_TODO);
        }
        if (tvAcc != null) {
            tvAcc.setText(auto ? (conn ? "③ 已连接" : "③ 正在连接…") : "③ 未开启");
            tvAcc.setTextColor(auto ? C_DONE : C_TODO);
        }
        paintStepButton(btnStepRestrict, rst);
        paintStepButton(btnStepAcc, auto && conn);
        if (tvOverlayGuide != null) {
            boolean ok = GuideOverlay.canDraw(this);
            tvOverlayGuide.setText(ok
                    ? "设置页跟随提示已开启（跳到系统设置时，底部会显示引导卡片）"
                    : "开启「设置页跟随提示」（可选）：跳到系统设置时显示引导卡片");
            tvOverlayGuide.setTextColor(ok ? C_DONE : C_SUB);
        }

        if (!(rst && auto)) {
            // 引导页、或主动跳过授权的人，不强行踢回权限页
            boolean skipped = Prefs.flag(this, KEY_PERM_SKIPPED);
            if (view != V_PERM && view != V_ONBOARD && !skipped) {
                view = V_PERM;
                showView();
            }
        } else if (view == V_PERM) {
            toList();
        } else if (view == V_LIST) {
            refreshList(false);
        } else if (view == V_DETAIL) {
            refreshDetailState();
        }
    }

    /**
     * 系统「无障碍」总开关里是否登记了本服务。
     * 之前用 contains 裸匹配，遇到多个服务/短名缩写容易误判；改成按冒号切分逐项比对
     * ComponentName（flattenToString / flattenToShortString 两种写法都认）。
     */
    private boolean isAutoOn() {
        try {
            String s = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (s == null || s.length() == 0) return false;
            android.content.ComponentName me = new android.content.ComponentName(
                    getPackageName(), AutoService.class.getName());
            String full = me.flattenToString();
            String shorty = me.flattenToShortString();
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

    // ==================== 左右滑 + 返回 ====================

    /** 内容区：横向拖一下就翻页；竖着还是照常滚动列表 */
    private class SwipeFrame extends FrameLayout {
        private float x0, y0;
        private boolean caught;

        SwipeFrame(android.content.Context c) {
            super(c);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0 = ev.getX();
                    y0 = ev.getY();
                    caught = false;
                    if (view == V_DETAIL) return false; // 详情页要能选文字、拖光标
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!caught) {
                        float dx = ev.getX() - x0, dy = ev.getY() - y0;
                        if (Math.abs(dx) > dip(24) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                            caught = true;
                            return true;   // 横滑由这一层接管，卡片不会误点
                        }
                    }
                    break;
                default:
                    break;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() == MotionEvent.ACTION_UP && caught) {
                float dx = ev.getX() - x0;
                if (Math.abs(dx) > getWidth() * 0.14f) {
                    if (dx < 0) swipePage(+1);
                    else swipePage(-1);
                }
                caught = false;
                return true;
            }
            if (ev.getActionMasked() == MotionEvent.ACTION_CANCEL) caught = false;
            return caught;
        }
    }

    /** dir=+1 往后一页（手指左滑），-1 往前一页（手指右滑）。不循环，到头就是到头 */
    private void swipePage(int dir) {
        if (view == V_PERM || view == V_ONBOARD) return;
        if (view == V_DETAIL) {
            if (dir < 0) {            // 详情页右滑 = 返回列表
                saveQuietly();
                slide(dir);
                toList();
            }
            return;
        }
        int[] seq = {V_LIST, V_SET, V_HELP};
        int at = 0;
        for (int i = 0; i < seq.length; i++) if (seq[i] == view) at = i;
        int next = at + dir;
        if (next < 0) {
            // 已经在最左边（应用），还往右拉 —— 就是返回手势，退出应用
            finish();
            return;
        }
        if (next >= seq.length) {
            // 已到最右边（帮助），再往左拉不动，只给个回弹提示
            bounce(dir);
            return;
        }
        int nv = seq[next];
        tab = nv == V_LIST ? 0 : (nv == V_SET ? 2 : 3);
        view = nv;
        if (nv == V_SET) refreshSpeedLabel();
        slide(dir);
        showView();
    }

    /** 到边了，轻轻弹一下，让人知道已经到头 */
    private void bounce(int dir) {
        try {
            content.animate().translationX(dir * dip(S_MD)).setDuration(Ui.D_FAST).withEndAction(new Runnable() {
                public void run() {
                    content.animate().translationX(0).setDuration(Ui.D_MID).start();
                }
            }).start();
        } catch (Throwable ignored) {
        }
    }

    private void slide(int dir) {
        try {
            content.setTranslationX(dir * content.getWidth() * 0.14f);
            content.setAlpha(0.72f);
            content.animate().translationX(0).alpha(1f).setDuration(Ui.D_MID)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        } catch (Throwable ignored) {
        }
    }

    /** 权限页返回：从设置进来回设置，从添加进来回主页；首次授权流程仍按退出处理 */
    private void backFromPerm() {
        int from = permBackTo;
        permBackTo = -1;
        if (from == V_SET) {
            view = V_SET;
            tab = 2;
            showView();
        } else if (from == V_LIST) {
            toList();
        } else {
            super.onBackPressed();
        }
    }

    /** 从设置页重看引导后返回设置页；首次引导仍按退出处理 */
    private void backFromOnboard() {
        ui.removeCallbacks(demoRunner);
        if (onboardBackTo == V_SET) {
            onboardBackTo = -1;
            view = V_SET;
            tab = 2;
            showView();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onBackPressed() {
        if (view == V_DETAIL) {
            saveQuietly();
            toList();
            return;
        }
        if (view == V_SET_SUB) {
            view = V_SET;
            showView();
            return;
        }
        if (view == V_SET || view == V_HELP) {
            toList();
            return;
        }
        if (view == V_PERM) {
            backFromPerm();
            return;
        }
        if (view == V_ONBOARD) {
            backFromOnboard();
            return;
        }
        super.onBackPressed();
    }

    // ==================== 小工具 ====================

    private int dip(int v) {
        return (int) (getResources().getDisplayMetrics().density * v);
    }

    private LinearLayout.LayoutParams btnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dip(S_MD);
        return lp;
    }

    private LinearLayout.LayoutParams btnSmallLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dip(S_SM);
        return lp;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
