import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import ru.dsh.pogoda.WeatherData;
import ru.dsh.pogoda.WeatherIcons;
import ru.dsh.pogoda.WeatherParser;

public class ParserTest {
    public static void main(String[] args) throws Exception {
        String path = args.length > 0 ? args[0] : "/tmp/pogoda.html";
        String html = new String(
                Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
        WeatherData d = WeatherParser.parse(html);

        System.out.println("temp=" + d.temp);
        System.out.println("feels=" + d.feels);
        System.out.println("condition=" + d.condition);
        System.out.println("today=" + d.hasToday + " " + d.todayMin + ".." + d.todayMax);
        System.out.println("tomorrow=" + d.hasTomorrow + " " + d.tomorrowMin + ".." + d.tomorrowMax);
        System.out.println("wind=" + d.wind);
        System.out.println("humidity=" + d.humidity);
        System.out.println("pressure=" + d.pressure);
        System.out.println("isNight=" + d.isNight
                + " sunrise=" + d.sunriseMinutes + " sunset=" + d.sunsetMinutes);
        for (WeatherData.Hour h : d.hours) {
            System.out.println("hour " + h.time + " = " + h.temp
                    + ", " + h.condition + ", night=" + h.night);
        }
        for (WeatherData.Day day : d.days) {
            System.out.println("day " + day.label + " " + day.min + ".." + day.max
                    + " " + day.condition);
        }

        check(d.temp == -9, "current temp");
        check(d.feels == -15, "feels like");
        check(!d.condition.isEmpty(), "condition");
        check(d.hasToday && d.todayMin == -13 && d.todayMax == -9, "today range");
        check(d.hasTomorrow && d.tomorrowMin == -11 && d.tomorrowMax == -9, "tomorrow range");
        check("4 м/с, восточный".equals(d.wind), "wind");
        check("79%".equals(d.humidity), "humidity");
        check("763".equals(d.pressure), "pressure");
        check(d.isNight, "current day/night flag from Yandex icon");
        check(d.sunriseMinutes == 8 * 60 + 53, "sunrise");
        check(d.sunsetMinutes == 16 * 60 + 28, "sunset");
        check(d.hours.size() == 5, "five hours");
        check("20:00".equals(d.hours.get(0).time) && d.hours.get(0).temp == -9, "first hour");
        check("00:00".equals(d.hours.get(4).time), "last hour label without weekday");
        for (WeatherData.Hour h : d.hours) {
            check(!h.condition.isEmpty(), "hour condition for " + h.time);
            check(h.night, "hour is night for " + h.time);
        }
        check(d.days.size() == 4, "four-day forecast");
        check("Сегодня".equals(d.days.get(0).label), "day 1 label");
        check("Завтра".equals(d.days.get(1).label), "day 2 label");
        check("31 дек".equals(d.days.get(2).label), "day 3 short date");
        check("1 янв".equals(d.days.get(3).label), "day 4 short date");
        check(d.days.get(0).min == -13 && d.days.get(0).max == -9, "day 1 range");
        check(d.days.get(1).min == -11 && d.days.get(1).max == -9, "day 2 range");

        d.updatedAt = System.currentTimeMillis();
        WeatherData restored = WeatherData.fromJson(d.toJson());
        check(restored.temp == d.temp, "json temp");
        check(restored.condition.equals(d.condition), "json condition");
        check(restored.hours.size() == d.hours.size(), "json hours");
        check(restored.isNight == d.isNight, "json day/night");
        check(restored.hours.get(0).condition.equals(d.hours.get(0).condition), "json hour condition");
        check(restored.days.size() == d.days.size(), "json days");
        check(restored.days.get(2).label.equals(d.days.get(2).label), "json day label");
        check(WeatherData.formatRange(-13, -9).equals("−13…−9°"), "range format");

        check(WeatherIcons.kindFor("Пасмурно", false) == WeatherIcons.Kind.OVERCAST, "overcast icon");
        check(WeatherIcons.kindFor("Облачно с прояснениями", false) == WeatherIcons.Kind.PARTLY_DAY,
                "partly cloudy day icon");
        check(WeatherIcons.kindFor("Облачно с прояснениями", true) == WeatherIcons.Kind.PARTLY_NIGHT,
                "partly cloudy night icon");
        check(WeatherIcons.kindFor("Ясно", false) == WeatherIcons.Kind.CLEAR_DAY, "clear day icon");
        check(WeatherIcons.kindFor("Ясно", true) == WeatherIcons.Kind.CLEAR_NIGHT, "clear night icon");
        check(WeatherIcons.kindFor("Небольшой снег", false) == WeatherIcons.Kind.SNOW, "snow icon");
        check(WeatherIcons.kindFor("Дождь", false) == WeatherIcons.Kind.RAIN, "rain icon");
        check(WeatherIcons.kindFor("Мокрый снег", false) == WeatherIcons.Kind.SLEET, "sleet icon");
        check(WeatherIcons.kindFor("Туман", false) == WeatherIcons.Kind.FOG_DAY, "fog day icon");
        check(WeatherIcons.kindFor("Туман", true) == WeatherIcons.Kind.FOG_NIGHT, "fog night icon");
        check(WeatherIcons.kindFor("Гроза", true) == WeatherIcons.Kind.THUNDER_NIGHT,
                "thunder night icon");
        check(WeatherIcons.kindFor("Переменная облачность", false) == WeatherIcons.Kind.PARTLY_DAY,
                "variable cloudiness icon");
        check(WeatherIcons.kindFor("Облачно", false) == WeatherIcons.Kind.CLOUDY, "cloudy icon");

        System.out.println("ALL PARSER TESTS PASSED");
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError("FAILED: " + name);
        System.out.println("ok - " + name);
    }
}
