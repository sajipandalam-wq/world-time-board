package com.sajipandalam.worldtimeboard;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/** The widget, Large. SmallBoard and MediumBoard are the same widget with another size to start from. The clocks tick by themselves; the sky is drawn again each hour and at each change of light. */
public class BoardWidget extends AppWidgetProvider {
    private static final String TICK = "com.sajipandalam.worldtimeboard.TICK";
    private static final int[][] WORDS = {
        {R.id.name0, R.id.weather0, R.id.time0, R.id.date0, R.id.sun0},
        {R.id.name1, R.id.weather1, R.id.time1, R.id.date1, R.id.sun1},
        {R.id.name2, R.id.weather2, R.id.time2, R.id.date2, R.id.sun2},
        {R.id.name3, R.id.weather3, R.id.time3, R.id.date3, R.id.sun3},
    };

    @Override public void onReceive(Context context, Intent intent) {
        if (TICK.equals(intent.getAction())) updateAll(context); else super.onReceive(context, intent);
    }
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) { updateAll(context); }
    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) { update(context, manager, id); }
    static final Class<?>[] SIZES = {SmallBoard.class, MediumBoard.class, BoardWidget.class};

    /** Every placed widget of every size. */
    private static int[] allIds(Context context, AppWidgetManager manager) {
        int[] all = new int[0];
        for (Class<?> c : SIZES) {
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, c));
            int[] both = java.util.Arrays.copyOf(all, all.length + ids.length);
            System.arraycopy(ids, 0, both, all.length, ids.length);
            all = both;
        }
        return all;
    }

    @Override public void onDisabled(Context context) {
        // The last widget of this size is gone: the clock stops only if no other size is placed.
        if (allIds(context, AppWidgetManager.getInstance(context)).length == 0)
            ((AlarmManager) context.getSystemService(Context.ALARM_SERVICE)).cancel(tick(context));
    }

    /** Draws every placed widget again, and sees to the next time. */
    static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = allIds(context, manager);
        if (ids.length == 0) return;
        for (int id : ids) update(context, manager, id);
        long next = Sky.nextChange(System.currentTimeMillis(), Store.cities(context)) + 1000;
        ((AlarmManager) context.getSystemService(Context.ALARM_SERVICE)).set(AlarmManager.RTC, next, tick(context));
        if (Store.isStale(context)) WeatherJob.schedule(context);
    }

    private static PendingIntent tick(Context context) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, BoardWidget.class).setAction(TICK),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void update(Context context, AppWidgetManager manager, int id) {
        Bundle o = manager.getAppWidgetOptions(id);
        int minW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), maxW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
        int minH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), maxH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (minW <= 0 || maxH <= 0) { minW = maxW = 320; minH = maxH = 220; } // a launcher that does not tell the size
        if (maxW <= 0) maxW = minW;
        if (minH <= 0) minH = maxH;
        // Upright, a widget is as narrow and as high as it gets; on its side, the other way round.
        RemoteViews upright = views(context, minW, maxH);
        manager.updateAppWidget(id, minW == maxW && minH == maxH ? upright : new RemoteViews(views(context, maxW, minH), upright));
    }

    /** The pattern of the 12 hour clock, its AM or PM smaller than the time. */
    private static CharSequence withHalf(Board.Label l) {
        SpannableString s = new SpannableString(Board.TIME_12 + " " + Board.HALF);
        s.setSpan(new RelativeSizeSpan(l.halfSize / l.size), Board.TIME_12.length(), s.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        if (l.halfColor != l.color) s.setSpan(new ForegroundColorSpan(l.halfColor), Board.TIME_12.length(), s.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        return s;
    }

    private static RemoteViews views(Context context, float w, float h) {
        float density = context.getResources().getDisplayMetrics().density;
        Board board = Paper.board(context, w, h, System.currentTimeMillis());
        City[] cities = Store.cities(context);
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.board);
        // At most 800,000 pixels: the system limits how much picture a widget may hold.
        float scale = (float) Math.min(density, Math.sqrt(800000 / (w * h)));
        v.setImageViewBitmap(R.id.art, Paper.picture(context, board, w, h, scale));
        v.setContentDescription(R.id.art, board.describe());
        for (int[] city : WORDS) for (int word : city) v.setViewVisibility(word, View.GONE);
        for (Board.Label l : board.labels) {
            int word = WORDS[l.city][l.kind];
            v.setViewVisibility(word, View.VISIBLE);
            v.setViewPadding(word, Math.round(l.x * density), Math.round(l.top * density), 0, 0);
            v.setTextViewTextSize(word, TypedValue.COMPLEX_UNIT_PX, l.size * density);
            v.setTextColor(word, l.color);
            if (l.kind == Board.TIME || l.kind == Board.DATE) {
                CharSequence pattern = l.kind == Board.DATE ? Board.DATE_PATTERN : l.half == null ? Board.TIME_24 : withHalf(l);
                v.setString(word, "setTimeZone", cities[l.city].zone);
                v.setCharSequence(word, "setFormat12Hour", pattern);
                v.setCharSequence(word, "setFormat24Hour", pattern);
            } else {
                v.setTextViewText(word, l.text);
            }
        }
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
