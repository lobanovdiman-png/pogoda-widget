package ru.dsh.pogoda;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Builds RemoteViews for both widget sizes from the cached forecast. */
public final class WeatherWidgets {
    private WeatherWidgets() {}

    public static final String ACTION_REFRESH = "ru.dsh.pogoda.action.REFRESH";
    public static final String ACTION_TOGGLE_MODE = "ru.dsh.pogoda.action.TOGGLE_MODE";
    private static final String STATE_PREFS = "pogoda_widgets";

    public static boolean isDailyMode(Context context, int widgetId) {
        return context.getApplicationContext()
                .getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .getBoolean("days_" + widgetId, false);
    }

    public static void toggleMode(Context context, int widgetId) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE);
        boolean days = prefs.getBoolean("days_" + widgetId, false);
        prefs.edit().putBoolean("days_" + widgetId, !days).apply();
    }

    public static void clearMode(Context context, int widgetId) {
        context.getApplicationContext()
                .getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .edit().remove("days_" + widgetId).apply();
    }

    public static void updateAll(Context context) {
        Context app = context.getApplicationContext();
        updateFor(app, WeatherWidgetProvider.class, true);
        updateFor(app, WeatherWidgetProviderCompact.class, false);
    }

    private static void updateFor(
            Context context,
            Class<? extends AppWidgetProvider> provider,
            boolean full) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, provider));
        if (ids == null || ids.length == 0) return;

        WeatherData data = WeatherRepository.load(context);
        String error = WeatherRepository.getLastError(context);
        for (int id : ids) {
            RemoteViews views = full
                    ? buildFull(context, id, data, error)
                    : buildCompact(context, id, data, error);
            manager.updateAppWidget(id, views);
        }
    }

    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }

    private static PendingIntent openIntent(Context context) {
        Intent intent = new Intent(context, WeatherWebActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(context, 0, intent, flags());
    }

    private static PendingIntent refreshIntent(Context context, int widgetId) {
        Intent intent = new Intent(context, WeatherWidgetProvider.class);
        intent.setAction(ACTION_REFRESH);
        intent.setData(Uri.parse("pogoda://refresh/" + widgetId));
        return PendingIntent.getBroadcast(context, 1000 + widgetId, intent, flags());
    }

    private static PendingIntent toggleIntent(Context context, int widgetId) {
        Intent intent = new Intent(context, WeatherWidgetProvider.class);
        intent.setAction(ACTION_TOGGLE_MODE);
        intent.setData(Uri.parse("pogoda://toggle/" + widgetId));
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        return PendingIntent.getBroadcast(context, 2000 + widgetId, intent, flags());
    }

    private static String conditionText(WeatherData data, String error) {
        if (data != null) {
            return data.condition.isEmpty() ? "Погода" : data.condition;
        }
        return error != null ? "Нет данных" : "Загрузка…";
    }

    public static int iconFor(String condition, boolean night) {
        switch (WeatherIcons.kindFor(condition, night)) {
            case CLEAR_DAY:
                return R.drawable.ic_w_clear_day;
            case CLEAR_NIGHT:
                return R.drawable.ic_w_clear_night;
            case PARTLY_DAY:
                return R.drawable.ic_w_partly_day;
            case PARTLY_NIGHT:
                return R.drawable.ic_w_partly_night;
            case OVERCAST:
                return R.drawable.ic_w_overcast;
            case RAIN:
                return R.drawable.ic_w_rain;
            case DRIZZLE:
                return R.drawable.ic_w_drizzle;
            case SNOW:
                return R.drawable.ic_w_snow;
            case SLEET:
                return R.drawable.ic_w_sleet;
            case FOG_DAY:
                return R.drawable.ic_w_fog_day;
            case FOG_NIGHT:
                return R.drawable.ic_w_fog_night;
            case THUNDER_DAY:
                return R.drawable.ic_w_thunder_day;
            case THUNDER_NIGHT:
                return R.drawable.ic_w_thunder_night;
            case HAIL:
                return R.drawable.ic_w_hail;
            case CLOUDY:
            default:
                return R.drawable.ic_w_cloudy;
        }
    }

    private static RemoteViews buildFull(
            Context context, int widgetId, WeatherData data, String error) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_weather);

        PendingIntent open = openIntent(context);
        PendingIntent refresh = refreshIntent(context, widgetId);
        PendingIntent toggle = toggleIntent(context, widgetId);
        v.setOnClickPendingIntent(R.id.widget_temp, open);
        v.setOnClickPendingIntent(R.id.widget_condition, open);
        v.setOnClickPendingIntent(R.id.widget_feels, open);
        v.setOnClickPendingIntent(R.id.widget_icon, toggle);
        v.setOnClickPendingIntent(R.id.widget_hours_row, toggle);
        v.setOnClickPendingIntent(R.id.widget_days_row, toggle);
        v.setOnClickPendingIntent(R.id.widget_city, open);
        v.setOnClickPendingIntent(R.id.widget_today, open);
        v.setOnClickPendingIntent(R.id.widget_tomorrow, open);
        v.setOnClickPendingIntent(R.id.widget_updated, open);
        v.setOnClickPendingIntent(R.id.widget_refresh, refresh);

        boolean has = data != null;

        v.setTextViewText(R.id.widget_temp, has ? WeatherData.formatTemp(data.temp) : "—");
        v.setTextViewText(R.id.widget_condition, conditionText(data, error));
        v.setTextViewText(R.id.widget_city, WeatherData.CITY);
        v.setImageViewResource(
                R.id.widget_icon,
                has ? iconFor(data.condition, data.isNight) : R.drawable.ic_w_cloudy);

        if (has) {
            v.setTextViewText(
                    R.id.widget_feels,
                    "Ощущается как " + WeatherData.formatTemp(data.feels));
            v.setViewVisibility(R.id.widget_feels, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.widget_feels, View.GONE);
        }

        if (has && data.hasToday) {
            v.setTextViewText(
                    R.id.widget_today,
                    "Сегодня " + WeatherData.formatRange(data.todayMin, data.todayMax));
            v.setViewVisibility(R.id.widget_today, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.widget_today, View.GONE);
        }

        if (has && data.hasTomorrow) {
            v.setTextViewText(
                    R.id.widget_tomorrow,
                    "Завтра " + WeatherData.formatRange(data.tomorrowMin, data.tomorrowMax));
            v.setViewVisibility(R.id.widget_tomorrow, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.widget_tomorrow, View.GONE);
        }

        String updated;
        int updatedColor;
        if (has) {
            String hm = new SimpleDateFormat("HH:mm", Locale.getDefault())
                    .format(new Date(data.updatedAt));
            if (error != null) {
                updated = "нет связи · " + hm;
                updatedColor = context.getColor(R.color.warn);
            } else {
                updated = "обновлено " + hm;
                updatedColor = context.getColor(R.color.muted);
            }
        } else if (error != null) {
            updated = "нет связи";
            updatedColor = context.getColor(R.color.warn);
        } else {
            updated = "загрузка…";
            updatedColor = context.getColor(R.color.muted);
        }
        v.setTextViewText(R.id.widget_updated, updated);
        v.setTextColor(R.id.widget_updated, updatedColor);

        int[] cols = {
                R.id.widget_hour1_col, R.id.widget_hour2_col, R.id.widget_hour3_col,
                R.id.widget_hour4_col, R.id.widget_hour5_col
        };
        int[] times = {
                R.id.widget_hour1_time, R.id.widget_hour2_time, R.id.widget_hour3_time,
                R.id.widget_hour4_time, R.id.widget_hour5_time
        };
        int[] temps = {
                R.id.widget_hour1_temp, R.id.widget_hour2_temp, R.id.widget_hour3_temp,
                R.id.widget_hour4_temp, R.id.widget_hour5_temp
        };
        int[] icons = {
                R.id.widget_hour1_icon, R.id.widget_hour2_icon, R.id.widget_hour3_icon,
                R.id.widget_hour4_icon, R.id.widget_hour5_icon
        };

        boolean daysMode = isDailyMode(context, widgetId);
        boolean canHours = has && !data.hours.isEmpty();
        boolean canDays = has && !data.days.isEmpty();
        boolean showDaysRow = canDays && (daysMode || !canHours);
        boolean showHoursRow = canHours && !showDaysRow;

        if (canHours) {
            for (int i = 0; i < cols.length; i++) {
                if (i < data.hours.size()) {
                    WeatherData.Hour h = data.hours.get(i);
                    v.setViewVisibility(cols[i], View.VISIBLE);
                    v.setTextViewText(times[i], h.time);
                    v.setTextViewText(temps[i], WeatherData.formatTemp(h.temp));
                    v.setImageViewResource(icons[i], iconFor(h.condition, h.night));
                } else {
                    v.setViewVisibility(cols[i], View.GONE);
                }
            }
        }
        v.setViewVisibility(
                R.id.widget_hours_row, showHoursRow ? View.VISIBLE : View.GONE);

        int[] dayCols = {
                R.id.widget_day1_col, R.id.widget_day2_col,
                R.id.widget_day3_col, R.id.widget_day4_col
        };
        int[] dayLabels = {
                R.id.widget_day1_label, R.id.widget_day2_label,
                R.id.widget_day3_label, R.id.widget_day4_label
        };
        int[] dayIcons = {
                R.id.widget_day1_icon, R.id.widget_day2_icon,
                R.id.widget_day3_icon, R.id.widget_day4_icon
        };
        int[] dayTemps = {
                R.id.widget_day1_temp, R.id.widget_day2_temp,
                R.id.widget_day3_temp, R.id.widget_day4_temp
        };
        if (canDays) {
            for (int i = 0; i < dayCols.length; i++) {
                if (i < data.days.size()) {
                    WeatherData.Day day = data.days.get(i);
                    v.setViewVisibility(dayCols[i], View.VISIBLE);
                    v.setTextViewText(dayLabels[i], day.label);
                    v.setTextViewText(
                            dayTemps[i], WeatherData.formatRange(day.min, day.max));
                    v.setImageViewResource(dayIcons[i], iconFor(day.condition, false));
                } else {
                    v.setViewVisibility(dayCols[i], View.GONE);
                }
            }
        }
        v.setViewVisibility(
                R.id.widget_days_row, showDaysRow ? View.VISIBLE : View.GONE);
        v.setViewVisibility(
                R.id.widget_divider,
                (showHoursRow || showDaysRow) ? View.VISIBLE : View.GONE);

        return v;
    }

    private static RemoteViews buildCompact(
            Context context, int widgetId, WeatherData data, String error) {
        RemoteViews v =
                new RemoteViews(context.getPackageName(), R.layout.widget_weather_compact);

        PendingIntent open = openIntent(context);
        PendingIntent refresh = refreshIntent(context, widgetId);
        v.setOnClickPendingIntent(R.id.widget_current, open);
        v.setOnClickPendingIntent(R.id.widget_city, open);
        v.setOnClickPendingIntent(R.id.widget_today, open);
        v.setOnClickPendingIntent(R.id.widget_refresh, refresh);

        boolean has = data != null;
        v.setTextViewText(R.id.widget_temp, has ? WeatherData.formatTemp(data.temp) : "—");
        v.setTextViewText(R.id.widget_condition, conditionText(data, error));
        v.setTextViewText(R.id.widget_city, WeatherData.CITY);
        v.setImageViewResource(
                R.id.widget_icon,
                has ? iconFor(data.condition, data.isNight) : R.drawable.ic_w_cloudy);

        if (has) {
            v.setTextViewText(
                    R.id.widget_feels,
                    "Ощущается " + WeatherData.formatTemp(data.feels));
            v.setViewVisibility(R.id.widget_feels, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.widget_feels, View.GONE);
        }

        if (has && data.hasToday) {
            v.setTextViewText(
                    R.id.widget_today,
                    "Сегодня " + WeatherData.formatRange(data.todayMin, data.todayMax));
            v.setViewVisibility(R.id.widget_today, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.widget_today, View.GONE);
        }

        return v;
    }
}
