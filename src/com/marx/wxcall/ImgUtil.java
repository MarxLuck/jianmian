package com.marx.wxcall;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.File;

/** 头像处理：居中裁成正方形 + 缩放到桌面上好看的尺寸 + 圆角。 */
public class ImgUtil {

    public static Bitmap load(String path, int size) {
        if (path == null || path.length() == 0) return null;
        File f = new File(path);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int sample = 1;
            int minSide = Math.min(o.outWidth, o.outHeight);
            while (minSide / sample > size * 2) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            Bitmap src = BitmapFactory.decodeFile(path, o2);
            if (src == null) return null;
            return round(square(src, size), size);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap square(Bitmap src, int size) {
        int w = src.getWidth();
        int h = src.getHeight();
        int side = Math.min(w, h);
        int x = (w - side) / 2;
        int y = (h - side) / 2;
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setFilterBitmap(true);
        cv.drawBitmap(src, new android.graphics.Rect(x, y, x + side, y + side),
                new android.graphics.Rect(0, 0, size, size), p);
        if (src != out) src.recycle();
        return out;
    }

    private static Bitmap round(Bitmap src, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        RectF r = new RectF(0, 0, size, size);
        float rad = size * 0.24f;
        cv.drawRoundRect(r, rad, rad, p);
        src.recycle();
        return out;
    }
}
