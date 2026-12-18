package com.sajipandalam.worldtimeboard;

/** Where the sun stands over a city, and the colors that go with it. No Android code in here. */
final class Sky {
    static final long MINUTE = 60000L, HOUR = 3600000L, DAY = 86400000L;

    static final int PHASE_DAY = 0, PHASE_DAWN = 1, PHASE_DUSK = 2, PHASE_NIGHT = 3;

    /** The colors of one phase. sky has 2 near tones, so that 2 neighbors with the same sky stay apart. */
    static final class Look {
        final int skyA, skyB, ring, sun, ink, cloud, rain;
        Look(int skyA, int skyB, int ring, int sun, int ink, int cloud, int rain) {
            this.skyA = skyA; this.skyB = skyB; this.ring = ring; this.sun = sun;
            this.ink = ink; this.cloud = cloud; this.rain = rain;
        }
    }

    private static final Look[] LIGHT = {
        new Look(0xFF55C4FF, 0xFF3DB4F5, 0xFF93DDFF, 0xFFFFD42E, 0xFF06233B, 0xFFFFFFFF, 0xFF0B4F8A),
        new Look(0xFFFF9A7B, 0xFFFF8C6C, 0xFFFFBBA3, 0xFFFFF0B8, 0xFF3A0A1E, 0xFFC9506C, 0xFF7A1F3D),
        new Look(0xFF8E2A8B, 0xFF7D2480, 0xFFAC4AA7, 0xFFFF9A3D, 0xFFFFFFFF, 0xFFE3B4E6, 0xFFFFFFFF),
        new Look(0xFF221E66, 0xFF2E2987, 0xFF453FA6, 0xFFF6EFD0, 0xFFFFFFFF, 0xFF8F89DC, 0xFF3F8CFF),
    };
    private static final Look[] DARK = {
        new Look(0xFF14629E, 0xFF0F5589, 0xFF2278BA, 0xFFFFC62E, 0xFFFFFFFF, 0xFFE3EEF8, 0xFF07365F),
        new Look(0xFFA63D4F, 0xFF96354A, 0xFFBF5465, 0xFFFFCF8F, 0xFFFFFFFF, 0xFFE58C98, 0xFFFFFFFF),
        new Look(0xFF6E2070, 0xFF601B66, 0xFF883389, 0xFFFF9A3D, 0xFFFFFFFF, 0xFFCF98D4, 0xFFFFFFFF),
        new Look(0xFF17154A, 0xFF201C61, 0xFF332E85, 0xFFEFE6C0, 0xFFFFFFFF, 0xFF7A74C9, 0xFF3F8CFF),
    };

    private Sky() {}

    static Look look(int phase, boolean dark) { return (dark ? DARK : LIGHT)[phase]; }

    /** The sun's height over the horizon in degrees (low-precision solar position, right to about a minute). */
    static double altitude(long ms, double lat, double lon) {
        double r = Math.PI / 180, n = ms / (double) DAY - 10957.5;
        double l = 280.46 + 0.9856474 * n, g = (357.528 + 0.9856003 * n) * r;
        double lam = (l + 1.915 * Math.sin(g) + 0.02 * Math.sin(2 * g)) * r;
        double eps = (23.439 - 0.0000004 * n) * r;
        double dec = Math.asin(Math.sin(eps) * Math.sin(lam));
        double ra = Math.atan2(Math.cos(eps) * Math.sin(lam), Math.cos(lam));
        double ha = (280.46061837 + 360.98564736629 * n + lon) * r - ra;
        return Math.asin(Math.sin(lat * r) * Math.sin(dec) + Math.cos(lat * r) * Math.cos(dec) * Math.cos(ha)) / r;
    }

    static boolean isDay(long ms, City c) { return altitude(ms, c.lat, c.lon) > -0.833; }

    static int phase(long ms, City c) {
        double a = altitude(ms, c.lat, c.lon);
        if (a > 8) return PHASE_DAY;
        if (a < -7) return PHASE_NIGHT;
        return altitude(ms + 10 * MINUTE, c.lat, c.lon) > a ? PHASE_DAWN : PHASE_DUSK;
    }

    /** The next sunrise or sunset after ms, or -1 if there is none in 40 hours (polar day or night). */
    static long nextFlip(long ms, City c) {
        boolean now = isDay(ms, c);
        long step = 5 * MINUTE;
        for (long t = ms + step; t < ms + 40 * HOUR; t += step) {
            if (isDay(t, c) == now) continue;
            long a = t - step, b = t;
            while (b - a > 1000) {
                long m = (a + b) / 2;
                if (isDay(m, c) == now) a = m; else b = m;
            }
            return b;
        }
        return -1;
    }

    /** When the picture has to be drawn again: the next full hour, change of color, sunrise or sunset. */
    static long nextChange(long now, City[] cities) {
        long best = (now / HOUR + 1) * HOUR;
        for (City c : cities) {
            int was = phase(now, c);
            boolean day = isDay(now, c);
            for (long t = now + MINUTE; t < best; t += MINUTE) {
                if (phase(t, c) != was || isDay(t, c) != day) { best = t; break; }
            }
        }
        return best;
    }
}
