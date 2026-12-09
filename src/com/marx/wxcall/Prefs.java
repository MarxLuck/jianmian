package com.marx.wxcall;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** 极简本地配置：每个联系人一条记录（备注名 + 头像照片路径 + 是否自动免提）。 */
public class Prefs {

    private static final String FILE = "wxcall";
    private static final String KEY = "entries";
    private static final String SEP = "\u0001";
    private static final String LINE = "\u0002";

    public static class Entry {
        public String target = "";
        public String photo = "";
        public boolean speaker = false;

        public Entry() {
        }

        public Entry(String target, String photo, boolean speaker) {
            this.target = target;
            this.photo = photo;
            this.speaker = speaker;
        }
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static List<Entry> all(Context c) {
        List<Entry> list = new ArrayList<Entry>();
        String raw = sp(c).getString(KEY, "");
        if (raw == null || raw.length() == 0) return list;
        for (String line : raw.split(LINE)) {
            if (line.length() == 0) continue;
            String[] p = line.split(SEP, -1);
            if (p.length < 3) continue;
            Entry e = new Entry(p[0], p[1], "1".equals(p[2]));
            list.add(e);
        }
        return list;
    }

    public static Entry get(Context c, String target) {
        if (target == null) return null;
        for (Entry e : all(c)) {
            if (target.equals(e.target)) return e;
        }
        return null;
    }

    public static void put(Context c, Entry e) {
        List<Entry> list = all(c);
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).target.equals(e.target)) {
                list.set(i, e);
                replaced = true;
                break;
            }
        }
        if (!replaced) list.add(e);
        save(c, list);
    }

    public static void remove(Context c, String target) {
        List<Entry> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).target.equals(target)) list.remove(i);
        }
        save(c, list);
    }

    public static void clear(Context c) {
        sp(c).edit().remove(KEY).apply();
    }

    /**
     * 示教脚本：步骤之间用 ; 分隔，一步之内多下用 | 分隔，每一下写 x,y,与上一下的间隔(ms)。
     * v4 换了格式和键名，老脚本不再读，避免按错位置乱点。
     */
    public static String getScript(Context c, String target) {
        if (target == null) return "";
        String s = sp(c).getString("script4_" + target, "");
        return s == null ? "" : s;
    }

    public static void putScript(Context c, String target, String script) {
        if (target == null) return;
        sp(c).edit().putString("script4_" + target, script == null ? "" : script).apply();
    }

    public static void clearScript(Context c, String target) {
        if (target == null) return;
        sp(c).edit().remove("script4_" + target).remove("script3_" + target)
                .remove("script_" + target).remove("script2_" + target).apply();
    }

    /** 权限自检用的开关位（省电、桌面快捷方式这些系统不给查询的，只能记住"做过了"） */
    public static boolean flag(Context c, String key) {
        return sp(c).getBoolean(key, false);
    }

    public static void setFlag(Context c, String key, boolean v) {
        sp(c).edit().putBoolean(key, v).apply();
    }

    public static String getStr(Context c, String key) {
        String s = sp(c).getString(key, "");
        return s == null ? "" : s;
    }

    public static void setStr(Context c, String key, String v) {
        sp(c).edit().putString(key, v == null ? "" : v).apply();
    }

    public static int getInt(Context c, String key, int def) {
        return sp(c).getInt(key, def);
    }

    public static void setInt(Context c, String key, int v) {
        sp(c).edit().putInt(key, v).apply();
    }

    /** 每次开始前是否把微信清回主界面：默认开着，起点稳比省那两三秒重要 */
    public static boolean cleanHome(Context c) {
        return sp(c).getBoolean("clean_home", true);
    }

    public static void setCleanHome(Context c, boolean v) {
        sp(c).edit().putBoolean("clean_home", v).apply();
    }

    private static void save(Context c, List<Entry> list) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : list) {
            sb.append(e.target).append(SEP).append(e.photo).append(SEP)
                    .append(e.speaker ? "1" : "0").append(LINE);
        }
        sp(c).edit().putString(KEY, sb.toString()).apply();
    }
}
