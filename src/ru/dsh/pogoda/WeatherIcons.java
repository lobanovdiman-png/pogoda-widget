package ru.dsh.pogoda;

import java.util.Locale;

/** Maps a Yandex condition phrase to an icon kind. */
public final class WeatherIcons {
    private WeatherIcons() {}

    public enum Kind {
        CLEAR_DAY, CLEAR_NIGHT,
        PARTLY_DAY, PARTLY_NIGHT,
        CLOUDY, OVERCAST,
        RAIN, DRIZZLE, SNOW, SLEET,
        FOG_DAY, FOG_NIGHT,
        THUNDER_DAY, THUNDER_NIGHT,
        HAIL
    }

    public static Kind kindFor(String condition, boolean night) {
        String s = condition == null ? "" : condition.toLowerCase(Locale.ROOT);

        if (s.contains("гроз") || s.contains("thunder")) {
            return night ? Kind.THUNDER_NIGHT : Kind.THUNDER_DAY;
        }
        if (s.contains("град") || s.contains("hail")) return Kind.HAIL;
        if ((s.contains("снег")
                && (s.contains("дожд") || s.contains("мокр") || s.contains("слякот")))
                || s.contains("sleet")) {
            return Kind.SLEET;
        }
        if (s.contains("морос") || s.contains("drizzle")) return Kind.DRIZZLE;
        if (s.contains("снег") || s.contains("метел") || s.contains("позем")
                || s.contains("snow")) {
            return Kind.SNOW;
        }
        if (s.contains("дожд") || s.contains("ливень") || s.contains("rain")) {
            return Kind.RAIN;
        }
        if (s.contains("туман") || s.contains("дымк") || s.contains("мгл")
                || s.contains("fog") || s.contains("haze") || s.contains("mist")) {
            return night ? Kind.FOG_NIGHT : Kind.FOG_DAY;
        }
        if (s.contains("пасмурн") || s.contains("overcast")) return Kind.OVERCAST;
        if (s.contains("прояснен") || s.contains("малооблач") || s.contains("переменн")
                || s.contains("небольшая облачность") || s.contains("partly")) {
            return night ? Kind.PARTLY_NIGHT : Kind.PARTLY_DAY;
        }
        if (s.contains("ясно") || s.contains("солнечн") || s.contains("clear")) {
            return night ? Kind.CLEAR_NIGHT : Kind.CLEAR_DAY;
        }
        if (s.contains("облачн") || s.contains("cloud")) return Kind.CLOUDY;
        return Kind.CLOUDY;
    }
}
