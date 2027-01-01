import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.GZIPInputStream;

import ru.dsh.pogoda.WeatherData;
import ru.dsh.pogoda.WeatherParser;

/** Mirrors WeatherRepository's HTTP code without Android dependencies. */
public class FetchTest {
    public static void main(String[] args) throws Exception {
        String url = "https://yandex.ru/pogoda/ru/samara?lat=53.207581&lon=50.177059";
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(12000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36");
        conn.setRequestProperty(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        conn.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.5");
        conn.setRequestProperty("Accept-Encoding", "gzip");

        int code = conn.getResponseCode();
        InputStream in = conn.getInputStream();
        String enc = conn.getContentEncoding();
        if (enc != null && enc.toLowerCase(Locale.US).contains("gzip")) {
            in = new GZIPInputStream(in);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        conn.disconnect();

        String html = new String(out.toByteArray(), StandardCharsets.UTF_8);
        System.out.println("HTTP " + code + ", encoding=" + enc + ", bytes=" + html.length());
        WeatherData d = WeatherParser.parse(html);
        System.out.println("LIVE: " + d.temp + "°, " + d.condition
                + ", today " + d.todayMin + ".." + d.todayMax
                + ", tomorrow " + d.tomorrowMin + ".." + d.tomorrowMax);
        if (d.condition.isEmpty() || d.hours.isEmpty()) {
            throw new AssertionError("LIVE PARSE FAILED");
        }
        System.out.println("LIVE FETCH TEST PASSED");
    }
}
