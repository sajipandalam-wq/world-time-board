package com.sajipandalam.worldtimeboard;

/** A city, and the forecast for it: the temperature (Celsius) and WMO weather code of each hour. */
final class City {
    final String name, zone;
    /** The state and country, to tell 2 places of one name apart. Empty if not known. */
    final String place;
    final double lat, lon;
    /** The 2 letter country code, for the flag. Empty if not known. */
    String country = "";

    /** Start of the first forecast hour in ms, or 0 with no forecast. */
    long from;
    double[] temps = new double[0];
    int[] codes = new int[0];

    City(String name, String place, String zone, double lat, double lon) {
        this.name = name; this.place = place; this.zone = zone; this.lat = lat; this.lon = lon;
    }

    City named(String name) { City c = new City(name, place, zone, lat, lon); c.country = country; return c; }
    City in(String country) { this.country = country; return this; }
    /** True if c lies within 5 km. */
    boolean isAt(City c) { return km(c.lat, c.lon) < 5; }
    double km(double lat2, double lon2) {
        double r = Math.PI / 180, a = Math.sin((lat2 - lat) * r / 2), b = Math.sin((lon2 - lon) * r / 2);
        return 12742 * Math.asin(Math.sqrt(a * a + Math.cos(lat * r) * Math.cos(lat2 * r) * b * b));
    }

    /** The forecast hour nearest to ms, or -1 with none. */
    int hourAt(long ms) {
        if (from == 0) return -1;
        long i = Math.round((ms - from) / (double) Sky.HOUR);
        return i >= 0 && i < temps.length && !Double.isNaN(temps[(int) i]) && codes[(int) i] >= 0 ? (int) i : -1;
    }
}
