package ru.dsh.pogoda;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.GZIPInputStream;

/** Network access, parsing and local cache for the weather widget. */
public final class WeatherRepository {
    private WeatherRepository() {}

    public static final String PREFS = "pogoda_yandex";
    public static final String SOURCE_URL =
            "https://yandex.ru/pogoda/ru/samara?lat=53.207581&lon=50.177059";

    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Synchronous network refresh; call from a background thread. */
    public static void fetchAndStore(Context context) {
        final Context app = context.getApplicationContext();
        final long now = System.currentTimeMillis();
        try {
            WeatherData data = fetchPage();
            data.updatedAt = now;
            prefs(app).edit()
                    .putString("data", data.toJson())
                    .putLong("lastSuccess", now)
                    .putLong("lastAttempt", now)
                    .remove("error")
                    .apply();
        } catch (Throwable t) {
            prefs(app).edit()
                    .putLong("lastAttempt", now)
                    .putString("error", describe(t))
                    .apply();
        }
    }

    public static void storeError(Context context, String message) {
        prefs(context).edit()
                .putLong("lastAttempt", System.currentTimeMillis())
                .putString("error", message)
                .apply();
    }

    private static WeatherData fetchPage() throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(SOURCE_URL).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
            conn.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.5");
            conn.setRequestProperty("Accept-Encoding", "gzip");

            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("Сервер Яндекса ответил " + code);
            }

            InputStream in = conn.getInputStream();
            String encoding = conn.getContentEncoding();
            if (encoding != null
                    && encoding.toLowerCase(Locale.US).contains("gzip")) {
                in = new GZIPInputStream(in);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            try {
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            } finally {
                in.close();
            }
            String html = new String(out.toByteArray(), StandardCharsets.UTF_8);

            if (html.contains("ShowCaptcha") || html.contains("SmartCaptcha")) {
                throw new IOException("Яндекс запросил проверку");
            }

            try {
                return WeatherParser.parse(html);
            } catch (Exception e) {
                throw new IOException("Изменился формат страницы", e);
            }
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String describe(Throwable t) {
        if (t instanceof UnknownHostException) return "Нет соединения";
        if (t instanceof SocketTimeoutException) return "Яндекс не отвечает";
        String msg = t.getMessage();
        if (msg != null) {
            if (msg.contains("проверку")) return "Яндекс запросил проверку";
            if (msg.startsWith("Сервер Яндекса")) return msg;
        }
        if (msg != null && msg.contains("Изменился формат")) return "Изменился формат страницы";
        return "Не удалось получить прогноз";
    }

    public static WeatherData load(Context context) {
        String raw = prefs(context).getString("data", null);
        if (raw == null) return null;
        try {
            return WeatherData.fromJson(raw);
        } catch (Exception e) {
            return null;
        }
    }

    public static String getLastError(Context context) {
        return prefs(context).getString("error", null);
    }

    public static long getLastAttempt(Context context) {
        return prefs(context).getLong("lastAttempt", 0L);
    }
}
