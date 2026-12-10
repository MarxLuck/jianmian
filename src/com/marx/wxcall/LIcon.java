package com.marx.wxcall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * 极简线性图标（自己画的，不占图片资源）。
 * 统一 0~100 的坐标格，按控件大小等比缩放；线宽 1.8dp、圆头，风格统一。
 */
public class LIcon extends View {

    public static final int BACK = 1;
    public static final int PLUS = 2;
    public static final int APPS = 3;
    public static final int SLIDERS = 4;
    public static final int HELP = 5;
    public static final int IMAGE = 6;
    public static final int PHONE = 7;
    public static final int TRASH = 8;
    public static final int LOG = 9;
    public static final int LOCK = 10;
    public static final int PLAY = 11;
    public static final int CHECK = 12;
    public static final int SPEAKER = 13;
    public static final int CAMERA = 14;
    public static final int CHEVRON = 15;   // 右箭头：设置项「可点进去」的提示
    public static final int REFRESH = 16;   // 循环箭头：重置/清主页

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int type = APPS;
    private int color = Ui.ICON_DEFAULT;
    private boolean filled = false;

    public LIcon(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    public LIcon type(int t) {
        type = t;
        invalidate();
        return this;
    }

    public LIcon color(int c) {
        color = c;
        invalidate();
        return this;
    }

    /** 实心模式：给圆形拨号钮这类需要「一眼看见」的地方用 */
    public LIcon fill(boolean f) {
        filled = f;
        invalidate();
        return this;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h) / 100f;
        float ox = (w - 100 * s) / 2f, oy = (h - 100 * s) / 2f;

        p.setColor(color);
        p.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.6f, 2.1f * getResources().getDisplayMetrics().density));
        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(s, s);
        drawIcon(canvas);
        canvas.restore();
    }

    private void drawIcon(Canvas c) {
        path.reset();
        switch (type) {
            case BACK:
                path.moveTo(64, 26);
                path.lineTo(38, 50);
                path.lineTo(64, 74);
                c.drawPath(path, p);
                break;
            case PLUS:
                path.moveTo(50, 28);
                path.lineTo(50, 72);
                path.moveTo(28, 50);
                path.lineTo(72, 50);
                c.drawPath(path, p);
                break;
            case APPS:
                c.drawRoundRect(new RectF(27, 27, 46, 46), 6, 6, p);
                c.drawRoundRect(new RectF(54, 27, 73, 46), 6, 6, p);
                c.drawRoundRect(new RectF(27, 54, 46, 73), 6, 6, p);
                c.drawRoundRect(new RectF(54, 54, 73, 73), 6, 6, p);
                break;
            case SLIDERS:
                path.moveTo(26, 34);
                path.lineTo(74, 34);
                path.moveTo(26, 50);
                path.lineTo(74, 50);
                path.moveTo(26, 66);
                path.lineTo(74, 66);
                c.drawPath(path, p);
                c.drawCircle(42, 34, 7, p);
                c.drawCircle(60, 50, 7, p);
                c.drawCircle(36, 66, 7, p);
                break;
            case HELP:
                c.drawCircle(50, 50, 23, p);
                path.moveTo(42, 42);
                path.quadTo(50, 33, 58, 42);
                path.quadTo(58, 49, 50, 52);
                path.lineTo(50, 58);
                c.drawPath(path, p);
                c.drawPoint(50, 68, p);
                break;
            case IMAGE:
                c.drawRoundRect(new RectF(26, 30, 74, 70), 6, 6, p);
                path.moveTo(30, 64);
                path.lineTo(44, 47);
                path.lineTo(55, 59);
                path.lineTo(63, 50);
                path.lineTo(70, 64);
                c.drawPath(path, p);
                c.drawCircle(37, 41, 4, p);
                break;
            case CAMERA:
                c.drawRoundRect(new RectF(26, 34, 74, 70), 8, 8, p);
                c.drawRoundRect(new RectF(40, 26, 60, 36), 4, 4, p);
                c.drawCircle(50, 52, 9, p);
                break;
            case PHONE:
                c.drawRoundRect(new RectF(24, 38, 62, 66), 6, 6, p);
                path.moveTo(62, 48);
                path.lineTo(76, 40);
                path.lineTo(76, 64);
                path.lineTo(62, 56);
                c.drawPath(path, p);
                break;
            case TRASH:
                path.moveTo(30, 34);
                path.lineTo(70, 34);
                path.moveTo(41, 26);
                path.lineTo(59, 26);
                path.moveTo(34, 34);
                path.lineTo(37, 74);
                path.lineTo(63, 74);
                path.lineTo(66, 34);
                path.moveTo(45, 45);
                path.lineTo(46, 65);
                path.moveTo(55, 45);
                path.lineTo(54, 65);
                c.drawPath(path, p);
                break;
            case LOG:
                c.drawRoundRect(new RectF(28, 26, 72, 74), 6, 6, p);
                path.moveTo(38, 42);
                path.lineTo(62, 42);
                path.moveTo(38, 52);
                path.lineTo(62, 52);
                path.moveTo(38, 62);
                path.lineTo(54, 62);
                c.drawPath(path, p);
                break;
            case LOCK:
                c.drawRoundRect(new RectF(30, 46, 70, 76), 7, 7, p);
                path.moveTo(38, 46);
                path.lineTo(38, 38);
                path.quadTo(50, 22, 62, 38);
                path.lineTo(62, 46);
                c.drawPath(path, p);
                break;
            case PLAY:
                path.moveTo(34, 28);
                path.lineTo(74, 50);
                path.lineTo(34, 72);
                path.close();
                c.drawPath(path, p);
                break;
            case CHECK:
                path.moveTo(30, 52);
                path.lineTo(45, 67);
                path.lineTo(72, 35);
                c.drawPath(path, p);
                break;
            case SPEAKER:
                c.drawRoundRect(new RectF(24, 40, 40, 60), 4, 4, p);
                path.moveTo(40, 44);
                path.lineTo(54, 32);
                path.lineTo(54, 68);
                path.lineTo(40, 56);
                c.drawPath(path, p);
                path.moveTo(63, 42);
                path.quadTo(70, 50, 63, 58);
                c.drawPath(path, p);
                break;
            case CHEVRON:
                path.moveTo(40, 28);
                path.lineTo(62, 50);
                path.lineTo(40, 72);
                c.drawPath(path, p);
                break;
            case REFRESH:
                path.moveTo(72, 44);
                path.quadTo(62, 22, 42, 26);
                path.quadTo(24, 30, 26, 50);
                c.drawPath(path, p);
                path.moveTo(26, 46);
                path.lineTo(25, 27);
                path.lineTo(44, 28);
                c.drawPath(path, p);
                path.moveTo(28, 56);
                path.quadTo(38, 78, 58, 74);
                path.quadTo(76, 70, 74, 50);
                c.drawPath(path, p);
                path.moveTo(74, 54);
                path.lineTo(75, 73);
                path.lineTo(56, 72);
                c.drawPath(path, p);
                break;
            default:
                c.drawCircle(50, 50, 24, p);
                break;
        }
    }
}
