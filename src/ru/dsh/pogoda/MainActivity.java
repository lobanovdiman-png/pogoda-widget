package ru.dsh.pogoda;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat timeFormat =
            new SimpleDateFormat("HH:mm", Locale.getDefault());

    private TextView textTemp;
    private ImageView imageIcon;
    private TextView textCondition;
    private TextView textDetails;
    private TextView textUpdated;
    private TextView textBackgroundStatus;
    private Button buttonBackground;

    private volatile boolean refreshing;
    private volatile boolean destroyed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        textTemp = findViewById(R.id.textTemp);
        imageIcon = findViewById(R.id.imageIcon);
        textCondition = findViewById(R.id.textCondition);
        textDetails = findViewById(R.id.textDetails);
        textUpdated = findViewById(R.id.textUpdated);
        textBackgroundStatus = findViewById(R.id.textBackgroundStatus);
        buttonBackground = findViewById(R.id.buttonBackground);

        findViewById(R.id.buttonAddFull).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pinWidget(WeatherWidgetProvider.class);
            }
        });
        findViewById(R.id.buttonAddCompact).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pinWidget(WeatherWidgetProviderCompact.class);
            }
        });
        findViewById(R.id.buttonRefresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startRefresh();
            }
        });
        findViewById(R.id.buttonOpen).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openYandex();
            }
        });
        buttonBackground.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestBackgroundPermission();
            }
        });

        render();
        WeatherScheduler.ensurePeriodic(this);
        WeatherScheduler.rescheduleAlarm(this);
        updateBackgroundStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        WeatherScheduler.ensurePeriodic(this);
        updateBackgroundStatus();
        refreshIfStale();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void pinWidget(Class<? extends AppWidgetProvider> provider) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(this);
            boolean ok = manager.requestPinAppWidget(
                    new ComponentName(this, provider), null, null);
            if (!ok) {
                Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_LONG).show();
        }
    }

    private void refreshIfStale() {
        if (refreshing) return;
        WeatherData data = WeatherRepository.load(this);
        if (data == null
                || System.currentTimeMillis() - data.updatedAt
                > WeatherScheduler.AUTO_FETCH_MIN_INTERVAL_MS) {
            startRefresh();
        }
    }

    private boolean ignoringBatteryOptimizations() {
        PowerManager manager = getSystemService(PowerManager.class);
        return manager != null
                && manager.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void updateBackgroundStatus() {
        if (textBackgroundStatus == null || buttonBackground == null) return;
        if (ignoringBatteryOptimizations()) {
            textBackgroundStatus.setText(R.string.background_allowed);
            textBackgroundStatus.setTextColor(getColor(R.color.accent));
            buttonBackground.setVisibility(View.GONE);
        } else {
            textBackgroundStatus.setText(R.string.background_limited);
            textBackgroundStatus.setTextColor(getColor(R.color.warn));
            buttonBackground.setVisibility(View.VISIBLE);
        }
    }

    private void requestBackgroundPermission() {
        try {
            Intent intent = new Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(
                        Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ex) {
                Toast.makeText(this, R.string.background_settings_failed,
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void openYandex() {
        try {
            Intent intent = new Intent(this, WeatherWebActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть страницу", Toast.LENGTH_SHORT).show();
        }
    }

    private void startRefresh() {
        if (refreshing) return;
        refreshing = true;
        render();
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                final Context app = getApplicationContext();
                WeatherRepository.fetchAndStore(app);
                WeatherWidgets.updateAll(app);
                WeatherScheduler.afterFetch(app);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) return;
                        refreshing = false;
                        render();
                    }
                });
            }
        }, "pogoda-activity-refresh");
        thread.start();
    }

    private void render() {
        WeatherData data = WeatherRepository.load(this);
        String error = WeatherRepository.getLastError(this);

        if (data == null) {
            imageIcon.setImageResource(R.drawable.ic_w_cloudy);
            textTemp.setText("—");
            textCondition.setText(error != null ? "Пока нет данных" : "Загрузка данных…");
            textDetails.setText("");
            textDetails.setVisibility(View.GONE);
        } else {
            imageIcon.setImageResource(
                    WeatherWidgets.iconFor(data.condition, data.isNight));
            textTemp.setText(WeatherData.formatTemp(data.temp));
            textCondition.setText(data.condition.isEmpty() ? "—" : data.condition);

            StringBuilder sb = new StringBuilder();
            sb.append("Ощущается как ").append(WeatherData.formatTemp(data.feels));
            if (data.hasToday) {
                sb.append("\nСегодня ")
                        .append(WeatherData.formatRange(data.todayMin, data.todayMax));
            }
            if (data.hasTomorrow) {
                sb.append("\nЗавтра ")
                        .append(WeatherData.formatRange(data.tomorrowMin, data.tomorrowMax));
            }
            if (!data.wind.isEmpty()) {
                sb.append("\nВетер ").append(data.wind);
            }
            if (!data.humidity.isEmpty()) {
                sb.append("\nВлажность ").append(data.humidity);
            }
            if (!data.pressure.isEmpty()) {
                sb.append("\nДавление ").append(data.pressure).append(" мм рт. ст.");
            }
            textDetails.setText(sb.toString());
            textDetails.setVisibility(View.VISIBLE);
        }

        if (refreshing) {
            textUpdated.setText("Обновление…");
            textUpdated.setTextColor(getColor(R.color.accent));
        } else if (error != null) {
            textUpdated.setText("Не удалось обновить: " + error);
            textUpdated.setTextColor(getColor(R.color.warn));
        } else if (data != null) {
            textUpdated.setText(
                    "Обновлено " + timeFormat.format(new Date(data.updatedAt)));
            textUpdated.setTextColor(getColor(R.color.accent));
        } else {
            textUpdated.setText("");
        }
    }
}
