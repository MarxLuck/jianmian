package com.marx.wxcall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.EditText;

/**
 * 浮动标签输入框：未输入时标签显示在框内，聚焦或有内容后缩小到框上方并一直显示。
 * 继承 EditText，外部.get/setText 等用法不变。
 */
public class FloatLabelEdit extends EditText {

    private String label = "";
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress = 0f;              // 0=框内大字，1=框上方小字
    private android.animation.ValueAnimator anim;

    private int colorIdle = Ui.LABEL_IDLE;
    private int colorFloat = Ui.PRIMARY;

    public FloatLabelEdit(Context c) {
        super(c);
        init();
    }

    public FloatLabelEdit(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        labelPaint.setAntiAlias(true);
        labelPaint.setTextAlign(Paint.Align.LEFT);
        labelPaint.setFakeBoldText(true);
        setHint("");                       // 用自绘标签代替系统 hint
        setTextColor(Ui.TEXT);
        // 顶部留出标签浮上去的空间
        int p = (int) (getResources().getDisplayMetrics().density * 22);
        setPadding(getPaddingLeft(), p, getPaddingRight(),
                (int) (getResources().getDisplayMetrics().density * 12));

        addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) { sync(); }
        });
        setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                sync();
            }
        });
    }

    public FloatLabelEdit label(String s) {
        label = s == null ? "" : s;
        invalidate();
        return this;
    }

    public FloatLabelEdit colors(int idle, int floating) {
        colorIdle = idle;
        colorFloat = floating;
        invalidate();
        return this;
    }

    /** 聚焦或有内容 → 标签浮到框上方；否则落回框内 */
    private void sync() {
        boolean up = isFocused() || (getText() != null && getText().length() > 0);
        float target = up ? 1f : 0f;
        if (Math.abs(target - progress) < 0.01f) return;
        if (anim != null) anim.cancel();
        anim = android.animation.ValueAnimator.ofFloat(progress, target);
        anim.setDuration(200);
        anim.setInterpolator(new AccelerateDecelerateInterpolator());
        anim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                progress = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (label.length() == 0) return;
        float density = getResources().getDisplayMetrics().density;
        float big = 17f * density, small = 11f * density;
        float size = big + (small - big) * progress;
        labelPaint.setTextSize(size);
        labelPaint.setColor(blend(colorIdle, colorFloat, progress));

        // 框内位置与输入文字对齐；框上方位置贴近顶部
        float yInside = getPaddingTop() + big * 0.78f;
        float yAbove = small * 1.02f;
        float y = yInside + (yAbove - yInside) * progress;
        canvas.drawText(label, getPaddingLeft(), y, labelPaint);
    }

    private static int blend(int a, int b, float t) {
        int ar = Color.red(a), ag = Color.green(a), ab = Color.blue(a);
        int br = Color.red(b), bg = Color.green(b), bb = Color.blue(b);
        return Color.argb(255,
                (int) (ar + (br - ar) * t),
                (int) (ag + (bg - ag) * t),
                (int) (ab + (bb - ab) * t));
    }
}
