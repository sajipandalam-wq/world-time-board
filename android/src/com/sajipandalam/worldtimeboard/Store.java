package com.sajipandalam.worldtimeboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The cities, the settings and the last forecast, kept on this phone. Weather and city search come from Open-Meteo. */
final class Store {
    static final int MOST = 4;
    private static final String FORECAST = "https://api.open-meteo.com/v1/forecast?hourly=temperature_2m,weather_code&timeformat=unixtime&past_hours=1&forecast_hours=36";
    private static final String SEARCH = "https://geocoding-api.open-meteo.com/v1/search?count=10&language=en&format=json&name=";

    private Store() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("board", Context.MODE_PRIVATE); }

    static City[] cities(Context context) {
        SharedPreferences p = prefs(context);
        City[] first = {
            new City("Dubai", "United Arab Emirates", "Asia/Dubai", 25.2, 55.27).in("AE"),
            new City("Kochi", "Kerala, India", "Asia/Kolkata", 9.93, 76.27).in("IN"),
            new City("New York", "New York, United States", "America/New_York", 40.71, -74.01).in("US"),
        };
        List<City> out = new ArrayList<City>();
        JSONObject wx = null;
        try {
            wx = new JSONObject(p.getString("wx", "{}"));
        } catch (JSONException e) {
            Log.w("WorldTimeBoard", "saved weather", e); // an unreadable forecast shows no weather
        }
        int count = Math.max(1, Math.min(p.getInt("count", first.length), MOST));
        for (int i = 0; i < count; i++) {
            City c = i < first.length ? first[i] : null;
            String saved = p.getString("city" + i, null);
            try {
                if (saved != null) {
                    JSONObject o = new JSONObject(saved);
                    c = new City(o.getString("name"), o.optString("place", ""), o.getString("zone"), o.getDouble("lat"), o.getDouble("lon")).in(o.optString("country", ""));
                }
            } catch (JSONException e) {
                Log.w("WorldTimeBoard", "saved city", e);
            }
            if (c == null) continue;
            try {
                if (wx != null && wx.has(key(c))) read(c, wx.getJSONObject(key(c)));
            } catch (JSONException e) {
                c.from = 0;
            }
            out.add(c);
        }
        return out.toArray(new City[0]);
    }

    private static synchronized void save(Context context, List<City> cities) {
        SharedPreferences.Editor e = prefs(context).edit();
        try {
            for (int i = 0; i < MOST; i++) {
                if (i >= cities.size()) { e.remove("city" + i); continue; }
                City c = cities.get(i);
                e.putString("city" + i, new JSONObject().put("name", c.name).put("place", c.place).put("zone", c.zone).put("lat", c.lat).put("lon", c.lon).put("country", c.country).toString());
            }
        } catch (JSONException x) {
            throw new IllegalStateException(x);
        }
        e.putInt("count", cities.size()).apply();
    }

    /** Puts c in place i, or after the last one. */
    static void setCity(Context context, int i, City c) {
        List<City> all = new ArrayList<City>(Arrays.asList(cities(context)));
        if (i < all.size()) all.set(i, c); else if (all.size() < MOST) all.add(c);
        save(context, all);
        prefs(context).edit().putLong("wxAt", 0).apply();
    }
    static void rename(Context context, int i, String name) {
        List<City> all = new ArrayList<City>(Arrays.asList(cities(context)));
        if (i < all.size()) { all.set(i, all.get(i).named(name)); save(context, all); }
    }
    static void remove(Context context, int i) {
        List<City> all = new ArrayList<City>(Arrays.asList(cities(context)));
        if (all.size() > 1 && i < all.size()) { all.remove(i); save(context, all); }
    }

    static boolean fahrenheit(Context c) { return prefs(c).getBoolean("fahrenheit", false); }
    static void setFahrenheit(Context c, boolean on) { prefs(c).edit().putBoolean("fahrenheit", on).apply(); }

    static boolean twelve(Context c) { return prefs(c).getBoolean("twelve", false); }
    static void setTwelve(Context c, boolean on) { prefs(c).edit().putBoolean("twelve", on).apply(); }

    /** True if a city came from version 1.0, which kept no state and country. */
    static boolean lacksPlace(Context context) {
        for (City c : cities(context)) if (c.place.isEmpty() || c.country.isEmpty()) return true;
        return false;
    }

    /** True if the forecast is older than 55 minutes. */
    static boolean isStale(Context c) {
        long age = System.currentTimeMillis() - prefs(c).getLong("wxAt", 0);
        return age < 0 || age > 55 * Sky.MINUTE || !prefs(c).contains("wx");
    }

    private static String key(City c) { return c.lat + "," + c.lon; }

    private static void read(City c, JSONObject hourly) throws JSONException {
        JSONArray time = hourly.getJSONArray("time"), temp = hourly.getJSONArray("temperature_2m"), code = hourly.getJSONArray("weather_code");
        int n = Math.min(time.length(), Math.min(temp.length(), code.length()));
        if (n == 0) throw new JSONException("no hours");
        c.temps = new double[n];
        c.codes = new int[n];
        for (int i = 0; i < n; i++) {
            c.temps[i] = temp.isNull(i) ? Double.NaN : temp.getDouble(i);
            c.codes[i] = code.isNull(i) ? -1 : code.getInt(i);
        }
        c.from = time.getLong(0) * 1000;
    }

    /** Gets a new forecast for all cities. Not on the main thread. */
    static synchronized void refresh(Context context) throws IOException, JSONException {
        City[] cities = cities(context);
        StringBuilder lat = new StringBuilder(), lon = new StringBuilder();
        for (City c : cities) {
            if (lat.length() > 0) { lat.append(','); lon.append(','); }
            lat.append(String.format(Locale.ROOT, "%.4f", c.lat));
            lon.append(String.format(Locale.ROOT, "%.4f", c.lon));
        }
        String text = get(FORECAST + "&latitude=" + lat + "&longitude=" + lon).trim();
        // For 1 city the answer is no list.
        JSONArray all = text.startsWith("{") ? new JSONArray().put(new JSONObject(text)) : new JSONArray(text);
        if (all.length() != cities.length) throw new JSONException("not one forecast for each city");
        JSONObject wx = new JSONObject();
        for (int i = 0; i < cities.length; i++) {
            JSONObject hourly = all.getJSONObject(i).getJSONObject("hourly");
            read(cities[i], hourly); // throws if it cannot be read: the old one then stays
            wx.put(key(cities[i]), hourly);
        }
        // A city that came while this was loading leaves the forecast old, so that the next run gets it too.
        boolean whole = true;
        for (City c : cities(context)) whole &= wx.has(key(c));
        prefs(context).edit().putString("wx", wx.toString()).putLong("wxAt", whole ? System.currentTimeMillis() : 0).apply();
    }

    /** Older versions kept no state, country or flag: looks them up once, by the same name and spot. Not on the main thread. */
    static void findPlaces(Context context) throws IOException, JSONException {
        for (City c : cities(context)) {
            if (!c.place.isEmpty() && !c.country.isEmpty()) continue;
            for (City found : search(c.name)) {
                if (!found.isAt(c)) continue;
                synchronized (Store.class) {
                    List<City> all = new ArrayList<City>(Arrays.asList(cities(context)));
                    for (int i = 0; i < all.size(); i++)
                        if (all.get(i).isAt(c)) {
                            City old = all.get(i);
                            all.set(i, new City(old.name, old.place.isEmpty() ? found.place : old.place, old.zone, old.lat, old.lon)
                                .in(old.country.isEmpty() ? found.country : old.country));
                        }
                    save(context, all);
                }
                break;
            }
        }
    }

    /** Looks for cities by name. Not on the main thread. */
    static List<City> search(String name) throws IOException, JSONException {
        JSONArray all = new JSONObject(get(SEARCH + URLEncoder.encode(name, "UTF-8"))).optJSONArray("results");
        List<City> out = new ArrayList<City>();
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject o = all.getJSONObject(i);
            String zone = o.optString("timezone", "");
            if (zone.isEmpty() || o.isNull("latitude") || o.isNull("longitude")) continue;
            String region = o.optString("admin1", ""), country = o.optString("country", "");
            String place = region.isEmpty() ? country : country.isEmpty() ? region : region + ", " + country;
            out.add(new City(o.getString("name"), place, zone, o.getDouble("latitude"), o.getDouble("longitude")).in(o.optString("country_code", "").toUpperCase(Locale.ROOT)));
        }
        return out;
    }

    private static String get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[8192];
            for (int n; (n = in.read(part)) > 0; ) {
                out.write(part, 0, n);
                if (out.size() > 2000000) throw new IOException("too long");
            }
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
