package com.sajipandalam.worldtimeboard;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** The board inside the app: the same drawing as the widget, its words painted here. */
final class BoardView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paper.FontRuler ruler = new Paper.FontRuler();
    private Board board;
    private Bitmap art;
    private final Runnable minute = new Runnable() {
        @Override public void run() { redraw(); }
    };

    BoardView(Context context) { super(context); }

    void redraw() {
        removeCallbacks(minute);
        if (getWidth() == 0 || getHeight() == 0) return;
        float density = getResources().getDisplayMetrics().density, w = getWidth() / density, h = getHeight() / density;
        long now = System.currentTimeMillis();
        board = Paper.board(getContext(), w, h, now);
        art = Paper.picture(getContext(), board, w, h, density);
        setContentDescription(board.describe());
        invalidate();
        if (isAttachedToWindow()) postDelayed(minute, Sky.MINUTE - now % Sky.MINUTE + 50);
    }

    void stop() { removeCallbacks(minute); }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) { redraw(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); stop(); }

    @Override protected void onDraw(Canvas canvas) {
        if (board == null) return;
        float density = getResources().getDisplayMetrics().density;
        canvas.drawBitmap(art, 0, 0, paint);
        for (Board.Label l : board.labels) {
            paint.setTypeface(l.bold ? Paper.BOLD : Paper.NORMAL);
            paint.setTextSize(l.size * density);
            paint.setColor(l.color);
            float x = l.x * density, y = (l.top + ruler.ascent(l.size, l.bold)) * density;
            canvas.drawText(l.text, x, y, paint);
            if (l.half == null) continue;
            x += paint.measureText(l.text);
            paint.setTextSize(l.halfSize * density);
            paint.setColor(l.halfColor);
            canvas.drawText(" " + l.half, x, y, paint);
        }
    }
}
