package com.sajipandalam.worldtimeboard;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The board itself: works out where each word stands, and draws the skies, suns, moons and weather.
 * All lengths are dp. No Android code in here, so the same class draws the widget, the app's screen
 * and the previews on a computer.
 */
final class Board {
    /** What a label shows. TIME and DATE tick by themselves on the Home screen. */
    static final int NAME = 0, WEATHER = 1, TIME = 2, DATE = 3, SUN = 4, KINDS = 5;
    static final String TIME_24 = "HH:mm", TIME_12 = "h:mm", HALF = "a", DATE_PATTERN = "EEE d";

    /** The drawing that the board needs from its host. */
    interface Pen {
        void rect(int color, float left, float top, float right, float bottom);
        void circle(int color, float cx, float cy, float r);
        void oval(int color, float left, float top, float right, float bottom);
        void roundRect(int color, float left, float top, float right, float bottom, float radius);
        void line(int color, float x1, float y1, float x2, float y2, float width);
        void polygon(int color, float[] xy);
        void clip(float left, float top, float right, float bottom);
        void unclip();
        /**
         * Draws picture name (square) into the box, at alpha 0 to 1. top: where in the picture the box starts, as a
         * part of its height (below 0: its top edge is stretched above it). left: the same across. size: the part of
         * the picture's height that the box shows. fade: how far, from the box's left, the picture fades in (0: none).
         */
        void picture(String name, float alpha, float l, float t, float r, float b, float left, float top, float size, float fade);
        /** A shade from color at the start (top, or left) to nothing at the end. */
        void shade(int color, float l, float t, float r, float b, boolean down);
        /** A thin glowing line round the whole board. */
        void glow(float w, float h);
    }

    /** The measures of the host's font. */
    interface Ruler {
        float width(String text, float size, boolean bold);
        /** From the top of a line to its baseline. */
        float ascent(float size, boolean bold);
        float lineHeight(float size, boolean bold);
    }

    static final class Label {
        int city, kind, color;
        String text;
        float x, top, size;
        boolean bold;
        /** After a time on the 12 hour clock: AM or PM, in a smaller size, 1 space after the time. Else null. */
        String half;
        float halfSize;
        int halfColor;
    }

    private static final int MOON = 0xFFF6EFD0, CRATER = 0xFFDDD2A6, BOLT = 0xFFFFD42E;
    private static final float RING = 1.3f, GAP = 12;
    private static final int YELLOW = 0xFFFFD42E, WHITE = 0xFFFFFFFF, SHADE = 0x8C050A28;
    /** The cities that have pictures, with the place that each shows. Any city within 30 km takes it. */
    private static final Object[][] SCENES = {{"dubai", 25.2, 55.27}, {"kochi", 9.93, 76.27}, {"newyork", 40.71, -74.01}};

    private static final int CLEAR = 0, FAIR = 1, CLOUDY = 2, FOG = 3, DRIZZLE = 4, RAIN = 5, SNOW = 6, STORM = 7;

    private final float w, h, scale;
    private final Ruler ruler;
    private final Band[] bands;
    private final int n;
    final List<Label> labels = new ArrayList<Label>();
    private final boolean flat, twelve;

    /** One city at this moment. */
    private static final class Band {
        Sky.Look look;
        int sky, kind = -1;
        boolean day, bare;
        double high;
        String scene, flag = "", plain;
        float night, textEnd;
        String half, name, temp = "", full = "", time, date, sun1 = "", sun2 = "", code;
        float left, top, width, height, r, cx, cy; // the disc, inside the band
    }

    /** One word in a row of the block: what it shows, at which size, and where it starts (-1: after the last). */
    private static final class Cell {
        final int kind;
        final float size;
        final boolean bold;
        final String[] text;
        float x = -1;
        Cell(int kind, float size, boolean bold, String[] text) { this.kind = kind; this.size = size; this.bold = bold; this.text = text; }
        Cell at(float x) { this.x = x; return this; }
    }

    Board(float w, float h, float fontScale, long now, City[] cities, boolean dark, boolean fahrenheit, boolean twelve, Ruler ruler) {
        this.w = w; this.h = h; this.ruler = ruler;
        this.scale = Math.max(0.85f, Math.min(fontScale, 1.3f));
        this.twelve = twelve;
        this.n = cities.length;
        this.bands = new Band[n];
        for (int i = 0; i < n; i++) bands[i] = band(cities[i], i, now, dark, fahrenheit, twelve);
        flat = h < 160 && w >= 200 && w / n >= (twelve ? 92 : 75) * scale;
        if (flat) layoutColumns(); else layoutBands();
    }

    private static Band band(City c, int i, long now, boolean dark, boolean fahrenheit, boolean twelve) {
        Band b = new Band();
        b.look = Sky.look(Sky.phase(now, c), dark);
        b.sky = i % 2 == 0 ? b.look.skyA : b.look.skyB;
        b.day = Sky.isDay(now, c);
        b.high = Math.min(Math.abs(Sky.altitude(now, c.lat, c.lon)) / 45, 1);
        b.plain = c.name;
        b.name = c.name;
        if (c.country.length() == 2) {
            b.flag = new String(Character.toChars(0x1F1E6 + c.country.charAt(0) - 'A')) + new String(Character.toChars(0x1F1E6 + c.country.charAt(1) - 'A'));
            b.name = c.name + " " + b.flag;
        }
        for (Object[] s : SCENES) if (c.km((Double) s[1], (Double) s[2]) < 30) b.scene = (String) s[0];
        // The night picture fades in from 4 degrees of sun to 6 under the horizon.
        double alt = Sky.altitude(now, c.lat, c.lon);
        b.night = (float) Math.max(0, Math.min(1, (4 - alt) / 10));
        String letters = c.name.replaceAll("[^\\p{L}]", "");
        b.code = letters.substring(0, Math.min(3, letters.length())).toUpperCase(Locale.ROOT);
        // The sunrise line needs no AM or PM: it says which one it is.
        String clock = twelve ? TIME_12 : TIME_24;
        b.time = format(clock, now, c.zone);
        b.half = twelve ? format(HALF, now, c.zone) : null;
        b.date = format(DATE_PATTERN, now, c.zone);
        int k = c.hourAt(now);
        if (k >= 0) {
            b.kind = kindOf(c.codes[k]);
            long t = Math.round(fahrenheit ? c.temps[k] * 1.8 + 32 : c.temps[k]);
            b.temp = (t < 0 ? "\u2212" + -t : "" + t) + (fahrenheit ? "\u00B0F" : "\u00B0C");
            b.full = b.temp + " " + wordOf(b.kind, b.day);
            if (b.scene != null) { b.temp = "\uD83C\uDF21 " + b.temp; b.full = "\uD83C\uDF21 " + b.full; }
        }
        long a = Sky.nextFlip(now, c), z = a < 0 ? -1 : Sky.nextFlip(a + 1000, c);
        if (a > 0) {
            b.sun1 = (b.day ? "Sunset " : "Sunrise ") + format(clock, a, c.zone);
            b.sun2 = b.sun1;
            if (z > 0) {
                String other = (b.day ? "Sunrise " : "Sunset ") + format(clock, z, c.zone);
                b.sun2 = b.day ? other + " \u00B7 " + b.sun1 : b.sun1 + " \u00B7 " + other;
            }
        }
        return b;
    }

    static String format(String pattern, long ms, String zone) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.getDefault());
        f.setTimeZone(TimeZone.getTimeZone(zone));
        return f.format(new Date(ms));
    }

    /** The weather codes of the WMO, in 8 kinds. */
    private static int kindOf(int k) {
        return k == 0 ? CLEAR : k <= 2 ? FAIR : k == 3 ? CLOUDY : k <= 48 ? FOG : k <= 57 ? DRIZZLE : k <= 67 ? RAIN
            : k <= 77 ? SNOW : k <= 82 ? RAIN : k <= 86 ? SNOW : STORM;
    }

    private static String wordOf(int kind, boolean day) {
        switch (kind) {
            case CLEAR: return day ? "Sunny" : "Clear";
            case FAIR: return "Fair";
            case CLOUDY: return "Cloudy";
            case FOG: return "Fog";
            case DRIZZLE: return "Drizzle";
            case RAIN: return "Rain";
            case SNOW: return "Snow";
            default: return "Storm";
        }
    }

    // ---- Words ----

    private static final int F_NAME = 0, F_TEMP = 1, F_FULL = 2, F_TIME = 3, F_DATE = 4, F_SUN1 = 5, F_SUN2 = 6, F_CODE = 7;

    private Cell cell(int kind, int field, float size, boolean bold) {
        String[] text = new String[n];
        for (int i = 0; i < n; i++) {
            Band b = bands[i];
            text[i] = field == F_NAME ? b.name : field == F_TEMP ? b.temp : field == F_FULL ? b.full : field == F_TIME ? b.time
                : field == F_DATE ? b.date : field == F_SUN1 ? b.sun1 : field == F_SUN2 ? b.sun2 : b.code;
        }
        return new Cell(kind, size * scale, bold, text);
    }
    private Cell name(float size) { return cell(NAME, F_NAME, size, true); }
    private Cell time(float size) { return cell(TIME, F_TIME, size, true); }
    private Cell date(float size) { return cell(DATE, F_DATE, size, false); }
    private Cell full(float size) { return cell(WEATHER, F_FULL, size, false); }
    private Cell temp(float size) { return cell(WEATHER, F_TEMP, size, false); }
    private Cell sun(int count) { return cell(SUN, count == 2 ? F_SUN2 : F_SUN1, 13, false); }

    /** The room that a word needs, for what it can turn into before the next picture too (a time, a date). */
    private float widthOf(Cell c, int i) {
        if (c.text[i].isEmpty()) return 0;
        if (c.kind == TIME) return widestTime(c);
        if (c.kind == DATE) return Math.max(ruler.width("Wed 30", c.size, c.bold), ruler.width(c.text[i], c.size, c.bold));
        return ruler.width(c.text[i], c.size, c.bold);
    }
    /** The widest time that any city can show in this hour: the dates then stand in 1 line, and near the time. */
    private float widestTime(Cell c) {
        float most = 0;
        for (String t : c.text) for (int tens = 0; tens < 6; tens++) for (int ones = 0; ones < 10; ones++)
            most = Math.max(most, ruler.width(t.substring(0, t.length() - 2) + tens + ones, c.size, c.bold));
        if (!twelve) return most;
        // At 9:59 the next minute is a digit longer, and the new picture can come a little late.
        for (String t : c.text) if (t.startsWith("9:")) most = Math.max(most, ruler.width("10:00", c.size, c.bold));
        float half = 0;
        for (Band b : bands) half = Math.max(half, ruler.width(" " + b.half, halfOf(c.size), c.bold));
        return most + Math.max(half, ruler.width(" PM", halfOf(c.size), c.bold));
    }
    private float halfOf(float size) { return Math.min(size, Math.max(size * 0.45f, 11 * scale)); }
    private float widest(Cell c) {
        float most = 0;
        for (int i = 0; i < n; i++) most = Math.max(most, widthOf(c, i));
        return most;
    }
    /** The most room that a name takes: a longer one is shortened. */
    private float longest = Float.MAX_VALUE;

    private float widthOf(Cell[] row, int i) {
        float x = 0, end = 0;
        for (Cell c : row) {
            float wide = c.kind == NAME ? Math.min(widthOf(c, i), longest) : widthOf(c, i);
            if (wide == 0) continue;
            float at = c.x >= 0 ? c.x : x;
            end = at + wide;
            x = end + GAP * 0.75f;
        }
        return end;
    }
    private float widthOf(Cell[][] block) {
        float most = 0;
        for (Cell[] row : block) for (int i = 0; i < n; i++) most = Math.max(most, widthOf(row, i));
        return most;
    }
    private float heightOf(Cell[] row) {
        float most = 0;
        for (Cell c : row) most = Math.max(most, ruler.lineHeight(c.size, c.bold));
        return most;
    }
    private float heightOf(Cell[][] block, float gap) {
        float sum = -gap;
        for (Cell[] row : block) sum += heightOf(row) + gap;
        return sum;
    }

    private void place(Cell[][] block, float gap, int i, float left, float top, float most) {
        for (Cell[] row : block) {
            float ascent = 0, x = 0;
            for (Cell c : row) ascent = Math.max(ascent, ruler.ascent(c.size, c.bold));
            for (Cell c : row) {
                if (c.text[i].isEmpty()) continue;
                Label l = new Label();
                Band b = bands[i];
                l.city = i; l.kind = c.kind; l.size = c.size; l.bold = c.bold; l.color = b.scene == null ? b.look.ink : WHITE;
                if (b.scene != null && c.kind == TIME) l.color = YELLOW;
                l.halfColor = b.scene == null ? b.look.ink : WHITE;
                float at = c.x >= 0 ? c.x : x;
                float limit = row.length == 1 ? most - at : Math.min(most - at - after(row, c, i), longest);
                l.text = c.text[i];
                // A name that does not fit drops its flag first.
                if (c.kind == NAME && ruler.width(l.text, c.size, true) > limit && l.text.equals(b.name)) l.text = b.plain;
                if (c.kind == NAME) l.text = shorten(l.text, c.size, limit);
                if (c.kind == TIME && twelve) { l.half = bands[i].half; l.halfSize = halfOf(c.size); }
                l.x = left + at;
                l.top = top + ascent - ruler.ascent(c.size, c.bold);
                labels.add(l);
                x = at + (c.kind == NAME ? Math.min(widthOf(c, i), limit) : widthOf(c, i)) + GAP * 0.75f;
            }
            top += heightOf(row) + gap;
        }
    }
    /** The room that the words after c take, in a row where they follow each other. */
    private float after(Cell[] row, Cell c, int i) {
        float sum = 0;
        boolean past = false;
        for (Cell k : row) {
            if (past && k.x < 0 && !k.text[i].isEmpty()) sum += widthOf(k, i) + GAP * 0.75f;
            past |= k == c;
        }
        return sum;
    }
    private String shorten(String s, float size, float most) {
        if (ruler.width(s, size, true) <= most) return s;
        while (s.length() > 1 && ruler.width(s + "\u2026", size, true) > most) s = s.substring(0, s.length() - 1);
        return s.trim() + "\u2026";
    }

    /** A widget as high as 1 row of icons: a column for each city, half a disc rising from the foot. */
    private void layoutColumns() {
        float wide = w / n, side = 12, room = wide - 2 * side, top = h < 130 ? 12 : 16;
        Cell[][] block = null;
        boolean some = hasWeather();
        for (float t : new float[] {30, 28, 24, 20, 17}) {
            Cell who = name(t >= 28 ? 15 : 13);
            if (widest(who) > room) who = name(13);
            if (widest(who) > room) who = cell(NAME, F_CODE, 13, true);
            float ws = t >= 28 ? 14 : 13;
            Cell sky = widest(full(ws)) <= room ? full(ws) : widest(full(13)) <= room ? full(13) : temp(13);
            Cell[][] b = some ? new Cell[][] {{who}, {time(t)}, {sky}} : new Cell[][] {{who}, {time(t)}};
            block = b;
            if (widthOf(b) <= room && heightOf(b, 0) + 24 <= h - top) break;
        }
        float under = top + heightOf(block, 0) + 6;
        for (int i = 0; i < n; i++) {
            Band b = bands[i];
            b.left = wide * i; b.top = 0; b.width = wide; b.height = h; b.bare = true;
            b.r = Math.max(8, Math.min((h - under) / RING, wide * 0.34f));
            b.cx = wide / 2; b.cy = h;
            place(block, 0, i, b.left + (i == 0 ? 16 : side), top, room);
        }
    }

    private boolean hasWeather() {
        for (Band b : bands) if (b.kind >= 0) return true;
        return false;
    }

    /** All other sizes: a band for each city from edge to edge, the words at its start, the disc at its end. */
    private void layoutBands() {
        float edge = w < 150 || h < 180 ? 16 : 20, high = h / n;
        float room = high - 2 * (high >= 90 ? 8 : high >= 60 ? 7 : 3);
        float gap = h >= 280 ? 3 : 0;
        boolean photos = false;
        for (Band b : bands) photos |= b.scene != null;
        // A picture can stand behind the end of the words; a disc needs its own room.
        float forDisc = w < 150 ? 34 : w < 250 ? 48 : photos ? 40 : 92;
        float most = w - edge - forDisc;
        Cell[][] block = null;
        // First with every name whole. If that leaves only a small time, with long names shortened.
        for (int pass = 0; pass < 2 && block == null; pass++) {
            longest = pass == 0 ? Float.MAX_VALUE : most * (w >= 250 ? 0.45f : 0.62f);
            for (Cell[][] b : candidates())
                if (timeOf(b) >= (pass == 0 ? 17 * scale : 0) && widthOf(b) <= most && heightOf(b, gap) <= room) { block = b; break; }
        }
        if (block == null) {
            // The least room with the largest text: the name over the time, or its first letters after it.
            block = new Cell[][] {{name(12)}, {time(14)}};
            if (heightOf(block, gap) > high - 4) block = new Cell[][] {{time(13), cell(NAME, F_CODE, 11, true)}};
        }
        float words = Math.min(widthOf(block), most), tall = heightOf(block, gap);
        for (Band b : bands) b.textEnd = edge + words;
        float free = w - edge - words - 8;
        for (int i = 0; i < n; i++) {
            Band b = bands[i];
            b.left = 0; b.top = high * i; b.width = w; b.height = high;
            b.r = Math.max(10, Math.min(high * 0.46f, free / RING));
            b.cx = w - Math.max(0, Math.min(b.r * 0.35f, free - b.r * RING));
            b.cy = high * (0.92f - 0.42f * (float) b.high);
            place(block, gap, i, edge, b.top + (high - tall) / 2, most);
        }
    }

    private static float timeOf(Cell[][] block) {
        float size = 0;
        for (Cell[] row : block) for (Cell c : row) if (c.kind == TIME) size = c.size;
        return size;
    }

    /** The blocks of words for this size, the best one first. The first that fits is taken. */
    private List<Cell[][]> candidates() {
        List<Cell[][]> all = new ArrayList<Cell[][]>();
        boolean wide = w >= 250, high = h >= 280;
        if (wide && high) {
            for (float t : new float[] {48, 42, 36, 30})
                for (int k = 2; k >= 1; k--) all.add(new Cell[][] {{name(17), full(15)}, {time(t), date(15)}, {sun(k)}});
            for (int k = 2; k >= 1; k--) all.add(new Cell[][] {{name(15), full(15)}, {time(28), date(13)}, {sun(k)}});
            for (float t : new float[] {36, 30, 26}) all.add(new Cell[][] {{name(15), full(15)}, {time(t), date(13)}});
        }
        if (wide) {
            for (float t : new float[] {34, 30, 26, 22, 18}) for (int s = 0; s < 2; s++) {
                float size = t >= 26 ? 15 : 13, col = Math.max(Math.min(widest(name(size)), longest), widest(time(t))) + 16;
                Cell[] under = s == 0 ? new Cell[] {time(t), date(13).at(col), sun(1).at(col + widest(date(13)) + GAP)} : new Cell[] {time(t), date(13).at(col)};
                all.add(new Cell[][] {{name(size), full(size).at(col)}, under});
            }
        }
        if (high) {
            for (float t : new float[] {36, 32, 28}) {
                all.add(new Cell[][] {{name(15), date(13)}, {time(t)}, {full(13)}, {sun(1)}});
                all.add(new Cell[][] {{name(15)}, {time(t)}, {full(13)}, {sun(1)}});
            }
            for (float t : new float[] {34, 28, 24, 20}) all.add(new Cell[][] {{name(15)}, {time(t)}, {temp(13), date(13)}});
        }
        for (float t : new float[] {34, 30, 26, 22}) all.add(new Cell[][] {{name(t >= 28 ? 15 : 13), temp(t >= 28 ? 15 : 13)}, {time(t)}});
        all.add(new Cell[][] {{name(13)}, {time(22), temp(13)}});
        all.add(new Cell[][] {{name(13)}, {time(17), temp(13)}});
        all.add(new Cell[][] {{name(12)}, {time(17)}});
        // Thin bands: all in 1 line.
        for (float t : new float[] {28, 24, 20, 17}) all.add(new Cell[][] {{time(t), name(t >= 24 ? 15 : 13), full(t >= 24 ? 15 : 13)}});
        for (float t : new float[] {24, 20, 17}) all.add(new Cell[][] {{time(t), name(13), temp(13)}});
        for (float t : new float[] {20, 17}) all.add(new Cell[][] {{time(t), name(13)}});
        return all;
    }

    // ---- Pictures ----

    void draw(Pen p) {
        for (int i = 0; i < n; i++) {
            Band b = bands[i];
            // To the pixel: a band reaches under the next one, so that no seam shows.
            p.rect(b.sky, b.left, b.top, w, h);
        }
        boolean photos = false;
        for (Band b : bands) {
            p.clip(b.left, b.top, b.left + b.width, b.top + b.height);
            if (b.scene == null) {
                disc(p, b);
                if (!b.bare) weather(p, b);
            } else {
                photos = true;
                scene(p, b);
            }
            p.unclip();
        }
        if (!photos) return;
        // Thin light lines between the cities, and the glowing edge.
        for (int i = 1; i < n; i++) {
            Band b = bands[i];
            if (flat) p.line(0x70FFFFFF, b.left, 0, b.left, h, 1);
            else p.line(0x70FFFFFF, 0, b.top, w, b.top, 1);
        }
        p.glow(w, h);
    }

    /**
     * The city's picture over its whole band, day and night blended by the sun. The landmark stands in the lower half
     * of the picture: a tall band shows all of it, its middle a little low; a flat band shows a slice of the skyline.
     */
    private void scene(Pen p, Band b) {
        float bw = b.width, bh = b.height, l = b.left, t = b.top;
        float[] parts = b.night <= 0 ? new float[] {0} : b.night >= 1 ? new float[] {1} : new float[] {0, 1};
        for (float k : parts) {
            String name = b.scene + (k == 0 ? "_day" : "_night");
            float alpha = k == 0 ? 1 : b.night;
            if (flat || bh >= bw * 0.9f) {
                // A tall band: the whole picture, its middle a little low, the words on its sky.
                float side = Math.max(bw, bh), size = bh / side, middle = 0.45f + 0.25f * (1 - size);
                p.picture(name, alpha, l, t, l + bw, t + bh, (1 - bw / side) / 2, middle - size / 2, size, 0);
            } else {
                // A wide band: its own sky behind the words, and the skyline at the end, fading in.
                p.picture(name, alpha, l, t, l + bw, t + bh, 0.4f, 0.02f, 0.004f, 0);
                // The skyline starts where the words end (a little under them, where it fades in).
                float size = 0.56f, side = bh / size, x = Math.max(l + bw - side, l + Math.min(b.textEnd, bw * 0.62f) - 28);
                float shown = l + bw - x;
                p.picture(name, alpha, x, t, l + bw, t + bh, Math.max(0, 1 - shown / side) / 2, 0.38f, size, Math.min(56, shown * 0.4f));
            }
        }
        if (flat || bh >= bw * 0.9f) p.shade(SHADE, l, t, l + bw, t + bh * 0.62f, true);
        else p.shade(SHADE & 0x60FFFFFF, l, t, l + bw * 0.6f, t + bh, false);
    }

    private static void disc(Pen p, Band b) {
        float cx = b.left + b.cx, cy = b.top + b.cy, r = b.r;
        p.circle(b.look.ring, cx, cy, r * RING);
        p.circle(b.day ? b.look.sun : MOON, cx, cy, r);
        // Craters only on a clear moon: behind a cloud they look like stains.
        if (b.day || !(b.bare || b.kind <= CLEAR || r < 24)) return;
        float[][] craters = {{-0.42f, -0.34f, 0.2f}, {-0.6f, 0.2f, 0.12f}, {-0.08f, 0.1f, 0.15f}};
        for (float[] k : craters) {
            float x = b.cx + r * k[0], y = b.cy + r * k[1], s = r * k[2];
            if (x + s <= b.width - 8 && y - s >= 8 && y + s <= b.height - 8) p.circle(CRATER, b.left + x, b.top + y, s);
        }
    }

    /** The weather over the disc: a cloud with a flat foot, with rain, snow or a bolt under it, or bars of fog. */
    private static void weather(Pen p, Band b) {
        float r = b.r, w = b.width, h = b.height;
        int kind = b.kind, color = b.look.cloud;
        if (kind <= CLEAR || r < 24) return;
        boolean wet = kind >= DRIZZLE;
        float end = Math.min(b.cx + r * 0.1f, w - 10), s = Math.min(r * 1.2f, r * 1.3f - 10) * (kind == FAIR ? 0.75f : 1), x = b.left + end - s;
        if (kind == FOG) {
            float y = b.top + Math.min(b.cy + r * 0.1f, h - 10 - r * 0.5f), bar = r * 0.13f;
            float[][] bars = {{0.15f, 1}, {0, 0.85f}, {0.25f, 0.9f}};
            for (int k = 0; k < 3; k++) p.roundRect(color, x + s * bars[k][0], y + k * r * 0.2f, x + s * bars[k][1], y + k * r * 0.2f + bar, bar / 2);
            return;
        }
        float y = b.top + (wet ? h - Math.max(r * 0.5f, r * 0.29f + 10) : Math.min(b.cy + r * 0.45f, h - 10));
        p.oval(color, x, y - s * 0.34f, x + s * 0.4f, y);
        p.oval(color, x + s * 0.2f, y - s * 0.52f, x + s * 0.72f, y);
        p.oval(color, x + s * 0.58f, y - s * 0.36f, x + s, y);
        p.rect(color, x + s * 0.2f, y - s * 0.2f, x + s * 0.8f, y);
        if (!wet) return;
        float top = y + r * 0.09f, foot = y + r * 0.26f;
        if (kind == STORM) {
            p.polygon(BOLT, new float[] {x + s * 0.56f, y - r * 0.08f, x + s * 0.36f, y + r * 0.13f, x + s * 0.48f, y + r * 0.13f,
                x + s * 0.42f, y + r * 0.29f, x + s * 0.64f, y + r * 0.05f, x + s * 0.52f, y + r * 0.05f});
            return;
        }
        for (float a : kind == DRIZZLE ? new float[] {0.35f, 0.65f} : new float[] {0.22f, 0.5f, 0.78f}) {
            if (kind == SNOW) p.circle(b.look.rain, x + s * a, (top + foot) / 2, r * 0.06f);
            else p.line(b.look.rain, x + s * a + r * 0.03f, top, x + s * a - r * 0.05f, foot, Math.max(2.5f, r * 0.06f));
        }
    }

    /** What a screen reader says of the whole board. */
    String describe() {
        StringBuilder s = new StringBuilder();
        for (Band b : bands) s.append(b.name).append(b.day ? ", sun up" : ", night").append(b.full.isEmpty() ? "" : ", " + b.full).append(". ");
        return s.toString().trim();
    }
}
