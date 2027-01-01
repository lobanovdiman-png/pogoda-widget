package ru.dsh.pogoda;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Parsed weather forecast for one location. */
public class WeatherData {
    public static final String CITY = "Самара";

    public String city = CITY;
    public int temp;
    public int feels;
    public String condition = "";
    public String wind = "";
    public String humidity = "";
    public String pressure = "";
    public boolean isNight;
    public int sunriseMinutes = -1;
    public int sunsetMinutes = -1;

    public boolean hasToday;
    public int todayMin;
    public int todayMax;
    public boolean hasTomorrow;
    public int tomorrowMin;
    public int tomorrowMax;

    public List<Hour> hours = new ArrayList<>();
    public List<Day> days = new ArrayList<>();
    public long updatedAt;

    public static class Hour {
        public final String time;
        public final int temp;
        public final String condition;
        public final boolean night;

        public Hour(String time, int temp, String condition, boolean night) {
            this.time = time;
            this.temp = temp;
            this.condition = condition;
            this.night = night;
        }
    }

    public static class Day {
        public final String label;
        public final String condition;
        public final int min;
        public final int max;

        public Day(String label, String condition, int min, int max) {
            this.label = label;
            this.condition = condition;
            this.min = min;
            this.max = max;
        }
    }

    public static String formatTemp(int t) {
        return number(t) + "°";
    }

    public static String formatRange(int min, int max) {
        if (min == max) return formatTemp(min);
        return number(min) + "…" + formatTemp(max);
    }

    private static String number(int t) {
        return t < 0 ? "−" + Math.abs(t) : String.valueOf(t);
    }

    public String toJson() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("city", city);
        root.put("temp", temp);
        root.put("feels", feels);
        root.put("condition", condition);
        root.put("wind", wind);
        root.put("humidity", humidity);
        root.put("pressure", pressure);
        root.put("isNight", isNight);
        root.put("sunriseMinutes", sunriseMinutes);
        root.put("sunsetMinutes", sunsetMinutes);
        root.put("hasToday", hasToday);
        root.put("todayMin", todayMin);
        root.put("todayMax", todayMax);
        root.put("hasTomorrow", hasTomorrow);
        root.put("tomorrowMin", tomorrowMin);
        root.put("tomorrowMax", tomorrowMax);
        root.put("updatedAt", updatedAt);
        JSONArray arr = new JSONArray();
        for (Hour h : hours) {
            JSONObject o = new JSONObject();
            o.put("time", h.time);
            o.put("temp", h.temp);
            o.put("condition", h.condition);
            o.put("night", h.night);
            arr.put(o);
        }
        root.put("hours", arr);
        JSONArray daysArr = new JSONArray();
        for (Day d : days) {
            JSONObject o = new JSONObject();
            o.put("label", d.label);
            o.put("condition", d.condition);
            o.put("min", d.min);
            o.put("max", d.max);
            daysArr.put(o);
        }
        root.put("days", daysArr);
        return root.toString();
    }

    public static WeatherData fromJson(String raw) throws JSONException {
        JSONObject root = new JSONObject(raw);
        WeatherData d = new WeatherData();
        d.city = root.optString("city", CITY);
        d.temp = root.optInt("temp");
        d.feels = root.optInt("feels", d.temp);
        d.condition = root.optString("condition", "");
        d.wind = root.optString("wind", "");
        d.humidity = root.optString("humidity", "");
        d.pressure = root.optString("pressure", "");
        d.isNight = root.optBoolean("isNight", false);
        d.sunriseMinutes = root.optInt("sunriseMinutes", -1);
        d.sunsetMinutes = root.optInt("sunsetMinutes", -1);
        d.hasToday = root.optBoolean("hasToday", false);
        d.todayMin = root.optInt("todayMin");
        d.todayMax = root.optInt("todayMax");
        d.hasTomorrow = root.optBoolean("hasTomorrow", false);
        d.tomorrowMin = root.optInt("tomorrowMin");
        d.tomorrowMax = root.optInt("tomorrowMax");
        d.updatedAt = root.optLong("updatedAt", 0L);
        JSONArray arr = root.optJSONArray("hours");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                d.hours.add(new Hour(
                        o.optString("time", ""),
                        o.optInt("temp"),
                        o.optString("condition", ""),
                        o.optBoolean("night", false)));
            }
        }
        JSONArray daysArr = root.optJSONArray("days");
        if (daysArr != null) {
            for (int i = 0; i < daysArr.length(); i++) {
                JSONObject o = daysArr.optJSONObject(i);
                if (o == null) continue;
                d.days.add(new Day(
                        o.optString("label", ""),
                        o.optString("condition", ""),
                        o.optInt("min"),
                        o.optInt("max")));
            }
        }
        return d;
    }
}
