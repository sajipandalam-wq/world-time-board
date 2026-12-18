package com.sajipandalam.worldtimeboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.LinearGradient;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Android's side of the board: its canvas and its font. */
final class Paper implements Board.Pen {
    static final Typeface NORMAL = Typeface.create("sans-serif", Typeface.NORMAL), BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    private static final float CORNER = 24;

    static final class FontRuler implements Board.Ruler {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Paint of(float size, boolean bold) {
            paint.setTypeface(bold ? BOLD : NORMAL);
            paint.setTextSize(size * 8); // large, so that hinting and whole pixels do not change the measure
            return paint;
        }
        @Override public float width(String text, float size, boolean bold) { return of(size, bold).measureText(text) / 8; }
        @Override public float ascent(float size, boolean bold) { return -of(size, bold).ascent() / 8; }
        @Override public float lineHeight(float size, boolean bold) { Paint p = of(size, bold); return (p.descent() - p.ascent()) / 8; }
    }

    private final Canvas canvas;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    private final Context context;
    private Paper(Context context, Canvas canvas) { this.context = context; this.canvas = canvas; }

    /** The board for a place of w x h dp, as everything stands at this moment. */
    static Board board(Context c, float w, float h, long now) {
        Configuration f = c.getResources().getConfiguration();
        boolean dark = (f.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return new Board(w, h, f.fontScale, now, Store.cities(c), dark, Store.fahrenheit(c), Store.twelve(c), new FontRuler());
    }

    /** The skies with round corners, scale pixels for each dp. */
    static Bitmap picture(Context context, Board b, float w, float h, float scale) {
        int wide = Math.max(1, Math.round(w * scale)), high = Math.max(1, Math.round(h * scale));
        Bitmap flat = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(flat);
        c.scale(wide / w, high / h);
        b.draw(new Paper(context, c));
        Bitmap round = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new BitmapShader(flat, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(round).drawRoundRect(new RectF(0, 0, wide, high), CORNER * scale, CORNER * scale, p);
        flat.recycle();
        return round;
    }

    @Override public void picture(String name, float alpha, float l, float t, float r, float b, float left, float top, float size, float fade) {
        int id = context.getResources().getIdentifier("scene_" + name, "drawable", context.getPackageName());
        if (id == 0) return;
        // Decoded no larger than the box needs: a widget's pictures must stay small.
        float[] m = new float[9];
        canvas.getMatrix().getValues(m);
        float side = (b - t) / size * m[0];
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(context.getResources(), id, o);
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (o.outHeight / (o.inSampleSize * 2) >= side) o.inSampleSize *= 2;
        o.inScaled = false;
        Bitmap bmp = BitmapFactory.decodeResource(context.getResources(), id, o);
        if (bmp == null) return;
        int sw = bmp.getWidth(), sh = bmp.getHeight();
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setAlpha(Math.round(alpha * 255));
        int layer = fade > 0 ? canvas.saveLayer(new RectF(l, t, r, b), null) : -1;
        float dpPerPx = (b - t) / (size * sh);
        int sl = Math.round(left * sw), sr = Math.min(sw, sl + Math.round((r - l) / dpPerPx));
        int st = Math.round(top * sh), sb = Math.round((top + size) * sh);
        if (st < 0) {
            // Above the picture: its top row, stretched.
            float under = t + -st * dpPerPx;
            canvas.drawBitmap(bmp, new android.graphics.Rect(sl, 0, sr, 1), new RectF(l, t, r, under), p);
            canvas.drawBitmap(bmp, new android.graphics.Rect(sl, 0, sr, Math.min(sh, sb)), new RectF(l, under, r, under + (Math.min(sh, sb)) * dpPerPx), p);
        } else {
            canvas.drawBitmap(bmp, new android.graphics.Rect(sl, st, sr, Math.min(sh, sb)), new RectF(l, t, r, t + (Math.min(sh, sb) - st) * dpPerPx), p);
        }
        if (layer >= 0) {
            Paint mask = new Paint();
            mask.setShader(new LinearGradient(l, t, l + fade, t, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
            mask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            canvas.drawRect(l, t, r, b, mask);
            canvas.restoreToCount(layer);
        }
        bmp.recycle();
    }
    @Override public void shade(int color, float l, float t, float r, float b, boolean down) {
        Paint p = new Paint();
        p.setShader(new LinearGradient(l, t, down ? l : r, down ? b : t, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRect(l, t, r, b, p);
    }
    @Override public void glow(float w, float h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF96DCFF);
        p.setStrokeWidth(4);
        p.setMaskFilter(new BlurMaskFilter(4, BlurMaskFilter.Blur.NORMAL));
        box.set(2, 2, w - 2, h - 2);
        canvas.drawRoundRect(box, CORNER - 2, CORNER - 2, p);
        p.setMaskFilter(null);
        p.setColor(0xE6E6F8FF);
        p.setStrokeWidth(1.2f);
        box.set(1.5f, 1.5f, w - 1.5f, h - 1.5f);
        canvas.drawRoundRect(box, CORNER - 1.5f, CORNER - 1.5f, p);
    }

    private Paint fill(int color) { paint.setStyle(Paint.Style.FILL); paint.setColor(color); return paint; }
    @Override public void rect(int color, float l, float t, float r, float b) { canvas.drawRect(l, t, r, b, fill(color)); }
    @Override public void circle(int color, float x, float y, float r) { canvas.drawCircle(x, y, r, fill(color)); }
    @Override public void oval(int color, float l, float t, float r, float b) { box.set(l, t, r, b); canvas.drawOval(box, fill(color)); }
    @Override public void roundRect(int color, float l, float t, float r, float b, float q) { box.set(l, t, r, b); canvas.drawRoundRect(box, q, q, fill(color)); }
    @Override public void line(int color, float x1, float y1, float x2, float y2, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        canvas.drawLine(x1, y1, x2, y2, paint);
    }
    @Override public void polygon(int color, float[] xy) {
        Path p = new Path();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        p.close();
        canvas.drawPath(p, fill(color));
    }
    @Override public void clip(float l, float t, float r, float b) { canvas.save(); canvas.clipRect(l, t, r, b); }
    @Override public void unclip() { canvas.restore(); }
}
