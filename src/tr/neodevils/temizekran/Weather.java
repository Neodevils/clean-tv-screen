package tr.neodevils.temizekran;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

final class Weather {
    static final String PLACE = "Arnavutköy";
    private static final String PREFS = "hava";
    private static final String URL_STR = "http://api.open-meteo.com/v1/forecast"
            + "?latitude=41.1836&longitude=28.7402"
            + "&hourly=temperature_2m,precipitation_probability,weather_code"
            + "&forecast_days=2&timezone=Europe%2FIstanbul";

    long fetchedAt;
    final List<Hour> hours = new ArrayList<Hour>();

    static final class Hour {
        int code;
        int rainProb;
        double temp;
        String time;

        int hour() {
            return Integer.parseInt(this.time.substring(11, 13));
        }

        String day() {
            return this.time.substring(0, 10);
        }
    }

    static Weather load(Context context, boolean refresh) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, 0);
        if (refresh) {
            try {
                String body = get(URL_STR);
                Weather weather = parse(body);
                weather.fetchedAt = System.currentTimeMillis();
                prefs.edit().putString("json", body).putLong("at", weather.fetchedAt).apply();
                return weather;
            } catch (Throwable th) {
            }
        }
        String cached = prefs.getString("json", null);
        if (cached == null) {
            return null;
        }
        try {
            Weather weather = parse(cached);
            weather.fetchedAt = prefs.getLong("at", 0L);
            return weather;
        } catch (Throwable th) {
            return null;
        }
    }

    private static String get(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        InputStream in = conn.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        in.close();
        conn.disconnect();
        return out.toString("UTF-8");
    }

    private static Weather parse(String body) throws Exception {
        JSONObject hourly = new JSONObject(body).getJSONObject("hourly");
        JSONArray time = hourly.getJSONArray("time");
        JSONArray temp = hourly.getJSONArray("temperature_2m");
        JSONArray rain = hourly.getJSONArray("precipitation_probability");
        JSONArray codes = hourly.getJSONArray("weather_code");
        Weather weather = new Weather();
        for (int i = 0; i < time.length(); i++) {
            Hour hour = new Hour();
            hour.time = time.getString(i);
            hour.temp = temp.optDouble(i, 0.0);
            hour.rainProb = rain.optInt(i, 0);
            hour.code = codes.optInt(i, 0);
            weather.hours.add(hour);
        }
        return weather;
    }

    static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    static String tomorrow() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date(System.currentTimeMillis() + 86400000));
    }

    Hour now() {
        String key = new SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).format(new Date());
        for (Hour hour : this.hours) {
            if (hour.time.startsWith(key)) {
                return hour;
            }
        }
        return this.hours.isEmpty() ? null : this.hours.get(0);
    }

    List<Hour> tonight() {
        List<Hour> out = new ArrayList<Hour>();
        String today = today();
        String tomorrow = tomorrow();
        for (Hour hour : this.hours) {
            if ((hour.day().equals(today) && hour.hour() >= 18)
                    || (hour.day().equals(tomorrow) && hour.hour() < 6)) {
                out.add(hour);
            }
        }
        return out;
    }

    Hour rainLaterToday() {
        String today = today();
        int hourNow = Integer.parseInt(new SimpleDateFormat("HH", Locale.US).format(new Date()));
        for (Hour hour : this.hours) {
            if (hour.day().equals(today) && hour.hour() >= hourNow
                    && isWet(hour.code) && hour.rainProb >= 50) {
                return hour;
            }
        }
        return null;
    }

    static boolean isWet(int code) {
        return code >= 51;
    }

    private static String category(int code) {
        if (code == 0) {
            return "acik";
        }
        if (code <= 2) {
            return "parcali";
        }
        if (code == 3) {
            return "bulutlu";
        }
        if (code == 45 || code == 48) {
            return "sisli";
        }
        if (code >= 51 && code <= 57) {
            return "cisenti";
        }
        if (code >= 61 && code <= 67) {
            return "yagmur";
        }
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            return "kar";
        }
        if (code < 80 || code > 82) {
            return code >= 95 ? "firtina" : "bulutlu";
        }
        return "saganak";
    }

    static String label(int code) {
        String c = category(code);
        if (c.equals("acik")) {
            return "Açık";
        }
        if (c.equals("parcali")) {
            return "Parçalı bulutlu";
        }
        if (c.equals("bulutlu")) {
            return "Bulutlu";
        }
        if (c.equals("sisli")) {
            return "Sisli";
        }
        if (c.equals("cisenti")) {
            return "Çisenti";
        }
        if (c.equals("yagmur")) {
            return "Yağmurlu";
        }
        if (c.equals("saganak")) {
            return "Sağanak";
        }
        if (c.equals("kar")) {
            return "Karlı";
        }
        if (c.equals("firtina")) {
            return "Fırtına";
        }
        return "";
    }

    static String symbol(int code, boolean night) {
        String c = category(code);
        if (c.equals("acik")) {
            return night ? "☾" : "☀";
        }
        if (c.equals("parcali")) {
            return night ? "☁" : "⛅";
        }
        if (c.equals("bulutlu")) {
            return "☁";
        }
        if (c.equals("sisli")) {
            return "≋";
        }
        if (c.equals("cisenti") || c.equals("yagmur") || c.equals("saganak")) {
            return "☂";
        }
        if (c.equals("kar")) {
            return "❄";
        }
        if (c.equals("firtina")) {
            return "⚡";
        }
        return "☁";
    }

    static String tonightCategory(List<Hour> hours) {
        int[] counts = new int[100];
        int wetCode = -1;
        for (Hour hour : hours) {
            if (isWet(hour.code) && hour.rainProb >= 40) {
                wetCode = Math.max(wetCode, hour.code);
            } else if (!isWet(hour.code) && hour.code < 100) {
                counts[hour.code]++;
            }
        }
        if (wetCode >= 0) {
            return category(wetCode);
        }
        int best = 0;
        for (int i = 1; i < 100; i++) {
            if (counts[i] > counts[best]) {
                best = i;
            }
        }
        return category(best);
    }
}
