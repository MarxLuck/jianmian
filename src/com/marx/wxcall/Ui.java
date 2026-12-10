package com.marx.wxcall;

/**
 * 全应用唯一的颜色与尺寸规范来源。
 *
 * 之前 ConfigActivity / PermSheet / GuideOverlay / FloatLabelEdit 各自把同一套
 * 色值写了一遍，改一处会漏其它几处。这里集中定义，各处只引用，色号一个都不改。
 *
 * 规范：一套暖灰中性底 + 一个绿色强调色；语义色只承载状态含义。
 */
public final class Ui {

    private Ui() {}

    // ── 中性底色 ──
    public static final int BG = 0xFFF7F8F7;          // 页面背景，极浅灰白
    public static final int CARD = 0xFFFFFFFF;        // 卡片纯白
    public static final int TEXT = 0xFF1C1917;        // 主文字，近黑
    public static final int SUB = 0xFF6B6560;         // 次级文字
    public static final int LINE = 0xFFE8EAE8;        // 淡边框
    public static final int PLACEHOLDER = 0xFFEDEEEC; // 图片占位

    // ── 绿色强调色（主色，全应用唯一强调色）──
    public static final int PRIMARY = 0xFF2E9E6B;
    public static final int PRIMARY_DEEP = 0xFF1F7A51;   // 按下态
    public static final int PRIMARY_SOFT = 0xFFE6F4EC;   // 浅绿底
    public static final int PRIMARY_TINT = 0xFFF1F9F4;   // 完成卡片浅绿底

    // ── 语义色：只表示状态，不参与装饰 ──
    public static final int TODO = 0xFFC77A16;        // 待完成，橙
    public static final int DONE = 0xFF2E9E6B;        // 已完成，同主色
    public static final int DANGER = 0xFFD13B32;      // 危险操作，红

    // ── 局部专用（保留原值，集中登记避免散落）──
    public static final int PHOTO_BG = 0xFFF3F5F3;    // 照片占位底
    public static final int PHOTO_ICON = 0xFFB7C4BC;  // 照片占位图标
    public static final int PHOTO_TEXT = 0xFF9AA69E;  // 照片占位提示文字
    public static final int LABEL_IDLE = 0xFF8A8F99;  // 浮动标签未聚焦
    public static final int ICON_DEFAULT = 0xFF17181A;// LIcon 默认线色
    public static final int SHEET_HANDLE = 0xFFDDDFDD;// 底部弹窗把手

    // ── 尺寸规范 ──
    public static final int R_CARD = 16;              // 卡片/按钮/输入框圆角
    public static final int R_PILL = 999;             // 胶囊全圆角
    public static final int S_XS = 4, S_SM = 8, S_MD = 12, S_LG = 16, S_SEC = 20;
    public static final int F_TITLE = 15, F_BODY = 14, F_SUB = 12, F_BTN = 16;
    public static final int F_PILL = 12, F_PAGE = 22, F_DISPLAY = 30;
    public static final int ICON = 20;                // 常规图标统一尺寸
    public static final int ICON_LARGE = 36;         // 大图标单独一档

    // 动效时长：收敛成三档，避免每个控件各写一个数
    public static final int D_FAST = 120, D_MID = 220, D_SLOW = 280;
}
