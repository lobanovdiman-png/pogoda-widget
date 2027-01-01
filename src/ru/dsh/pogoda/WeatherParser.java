package ru.dsh.pogoda;

import java.io.IOException;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

/**
 * Extracts current weather, today/tomorrow ranges and the next hours
 * from the public Yandex Weather page for Samara.
 */
public final class WeatherParser {
    private WeatherParser() {}

    private static final Pattern TEMP_NUM = Pattern.compile("[-−–—]?\\s*\\d+");
    private static final Pattern CURRENT_CONDITION =
            Pattern.compile("погода сейчас:\\s*([^.]+)\\.");
    private static final Pattern WIND =
            Pattern.compile("Скорость ветра\\s+([^.]+)\\.");
    private static final Pattern PRESSURE =
            Pattern.compile("Давление\\s+(\\d+)\\s*мм рт\\. ст\\.");
    private static final Pattern HUMIDITY =
            Pattern.compile("Влажность\\s+(\\d+%).");
    private static final Pattern SUN_TIMES =
            Pattern.compile("Восход\\s+(\\d{1,2}):(\\d{2}).*?Закат\\s+(\\d{1,2}):(\\d{2})");

    public static WeatherData parse(String html) throws IOException {
        Document doc = Jsoup.parse(html);
        WeatherData data = new WeatherData();
        data.city = WeatherData.CITY;

        Element tempEl = doc.selectFirst("span[class*=AppFactTemperature_value]");
        if (tempEl == null) tempEl = doc.selectFirst("[class*=AppFactTemperature_value]");
        if (tempEl == null) {
            throw new IOException("В ответе Яндекса нет текущей температуры");
        }
        data.temp = parseTemperature(tempEl.text());

        Element feelsEl = doc.selectFirst("[class*=FactWithCharacter_feels]");
        data.feels = feelsEl != null ? parseTemperature(feelsEl.text()) : data.temp;

        Element factP = doc.selectFirst("article[class*=FactWithCharacter_article] p");
        if (factP != null) {
            String text = factP.text();
            Matcher m = CURRENT_CONDITION.matcher(text);
            if (m.find()) data.condition = m.group(1).trim();

            m = WIND.matcher(text);
            if (m.find()) data.wind = m.group(1).trim();

            m = PRESSURE.matcher(text);
            if (m.find()) data.pressure = m.group(1).trim();

            m = HUMIDITY.matcher(text);
            if (m.find()) data.humidity = m.group(1).trim();

            m = SUN_TIMES.matcher(text);
            if (m.find()) {
                data.sunriseMinutes =
                        Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
                data.sunsetMinutes =
                        Integer.parseInt(m.group(3)) * 60 + Integer.parseInt(m.group(4));
            }
        }

        String factIcon = extractFactIcon(html);
        if (factIcon.endsWith("_n")) {
            data.isNight = true;
        } else if (factIcon.endsWith("_d")) {
            data.isNight = false;
        } else {
            data.isNight = isNightNow(data.sunriseMinutes, data.sunsetMinutes);
        }

        if (data.condition.isEmpty()) {
            for (Element script : doc.select("script[type*=ld+json]")) {
                Matcher m = Pattern.compile("Сейчас в\\s+[^,]+,\\s*([^,]+),\\s*температура воздуха")
                        .matcher(script.data());
                if (m.find()) {
                    data.condition = m.group(1).trim();
                    break;
                }
            }
        }

        parseDays(doc, data);
        parseHours(doc, data);
        return data;
    }

    private static String extractFactIcon(String html) {
        int start = html.indexOf("\"fact\":{");
        if (start < 0) start = html.indexOf("\\\"fact\\\":{");
        if (start < 0) return "";
        String window = html.substring(
                start, Math.min(html.length(), start + 3000)).replace("\\\"", "\"");
        Matcher m = Pattern.compile("\"icon\":\"([a-z_]+)\"").matcher(window);
        return m.find() ? m.group(1) : "";
    }

    private static boolean isNightNow(int sunrise, int sunset) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("Europe/Samara"));
        int minutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE);
        if (sunrise >= 0 && sunset >= 0) {
            return minutes < sunrise || minutes >= sunset;
        }
        return minutes < 7 * 60 || minutes >= 20 * 60;
    }

    private static void parseDays(Document doc, WeatherData data) {
        Elements articles = doc.select("article[class*=AppForecastDay_container]");
        Set<String> seen = new HashSet<>();
        int dayIndex = 0;

        for (Element art : articles) {
            String key = art.attr("data-day");
            if (key.isEmpty()) {
                Element h3 = art.selectFirst("h3");
                key = h3 != null ? h3.text() : "";
            }
            if (!seen.add(key)) continue;

            Element titleEl = art.selectFirst("h3");
            String title = titleEl != null
                    ? titleEl.text().replace('\u00A0', ' ').trim()
                    : "";

            Elements temps = art.select("[class*=AppForecastDayPart_temp]");
            if (temps.isEmpty()) continue;

            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;
            for (Element t : temps) {
                int v = parseTemperature(t.text());
                if (v < min) min = v;
                if (v > max) max = v;
            }

            Elements conditions = art.select("[class*=AppForecastDayPart_text]");
            String condition = "";
            if (!conditions.isEmpty()) {
                condition = conditions.size() > 1
                        ? conditions.get(1).text().trim()
                        : conditions.get(0).text().trim();
            }

            if (dayIndex == 0) {
                data.hasToday = true;
                data.todayMin = min;
                data.todayMax = max;
                if (data.condition.isEmpty()) data.condition = condition;
            } else if (dayIndex == 1) {
                data.hasTomorrow = true;
                data.tomorrowMin = min;
                data.tomorrowMax = max;
            }
            if (dayIndex < 4) {
                String label;
                if (dayIndex == 0) {
                    label = "Сегодня";
                } else if (dayIndex == 1) {
                    label = "Завтра";
                } else {
                    label = shortDate(title);
                }
                data.days.add(new WeatherData.Day(label, condition, min, max));
            }
            dayIndex++;
            if (dayIndex >= 4) break;
        }
    }

    private static String shortDate(String title) {
        int comma = title.indexOf(',');
        String date = comma >= 0 ? title.substring(comma + 1).trim() : title.trim();
        String[] parts = date.split("\\s+");
        if (parts.length >= 2) {
            String month = parts[1].toLowerCase(Locale.ROOT);
            String shortMonth = monthShort(month);
            if (shortMonth != null) return parts[0] + " " + shortMonth;
        }
        return date;
    }

    private static String monthShort(String month) {
        switch (month) {
            case "января": return "янв";
            case "февраля": return "фев";
            case "марта": return "мар";
            case "апреля": return "апр";
            case "мая": return "май";
            case "июня": return "июн";
            case "июля": return "июл";
            case "августа": return "авг";
            case "сентября": return "сен";
            case "октября": return "окт";
            case "ноября": return "ноя";
            case "декабря": return "дек";
            default: return null;
        }
    }

    private static void parseHours(Document doc, WeatherData data) {
        Elements items = doc.select("li[class*=AppHourlyItem_container]");
        Set<String> seen = new HashSet<>();
        for (Element li : items) {
            Element timeEl = li.selectFirst("time");
            Element tempEl = li.selectFirst("p[class*=AppHourlyItem_main]");
            if (timeEl == null || tempEl == null) continue;
            String time = timeEl.text().trim();
            Matcher tm = Pattern.compile("(\\d{1,2}:\\d{2})").matcher(time);
            if (tm.find()) time = tm.group(1);
            if (!seen.add(time)) continue;

            String condition = "";
            Element a11y = li.selectFirst("p[class*=A11Y_visuallyHidden]");
            if (a11y != null) {
                Matcher cm = Pattern.compile("°,\\s*([^,]+),\\s*Ощущается")
                        .matcher(a11y.text());
                if (cm.find()) condition = cm.group(1).trim();
            }

            int minutes = parseMinutes(time);
            boolean night;
            if (minutes >= 0 && data.sunriseMinutes >= 0 && data.sunsetMinutes >= 0) {
                night = minutes < data.sunriseMinutes || minutes >= data.sunsetMinutes;
            } else if (minutes >= 0) {
                night = minutes < 7 * 60 || minutes >= 20 * 60;
            } else {
                night = data.isNight;
            }

            data.hours.add(new WeatherData.Hour(
                    time, parseTemperature(tempEl.text()), condition, night));
            if (data.hours.size() >= 5) break;
        }
    }

    private static int parseMinutes(String time) {
        Matcher m = Pattern.compile("(\\d{1,2}):(\\d{2})").matcher(time == null ? "" : time);
        if (!m.find()) return -1;
        try {
            return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static int parseTemperature(String text) {
        if (text == null) return 0;
        Matcher m = TEMP_NUM.matcher(text);
        if (!m.find()) return 0;
        String s = m.group()
                .replace('−', '-')
                .replace('–', '-')
                .replace('—', '-')
                .replace(" ", "");
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
