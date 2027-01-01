package ru.dsh.pogoda;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Common receiver logic for both widget sizes. */
public class BaseWeatherWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        WeatherScheduler.ensurePeriodic(context);
        WeatherWidgets.updateAll(context);
    }

    @Override
    public void onEnabled(Context context) {
        super.onEnabled(context);
        WeatherScheduler.ensurePeriodic(context);
    }

    @Override
    public void onReceive(final Context context, final Intent intent) {
        super.onReceive(context, intent);
        String action = intent != null ? intent.getAction() : null;
        if (WeatherWidgets.ACTION_TOGGLE_MODE.equals(action)) {
            int widgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WeatherWidgets.toggleMode(context, widgetId);
                WeatherWidgets.updateAll(context);
            }
            return;
        }
        if (AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(action)
                || WeatherWidgets.ACTION_REFRESH.equals(action)) {

            final Context app = context.getApplicationContext();
            final boolean manual = WeatherWidgets.ACTION_REFRESH.equals(action);
            if (!manual) {
                long last = WeatherRepository.getLastAttempt(app);
                if (last > 0
                        && System.currentTimeMillis() - last
                        < WeatherScheduler.AUTO_FETCH_MIN_INTERVAL_MS) {
                    WeatherScheduler.ensurePeriodic(app);
                    return;
                }
            }
            final BroadcastReceiver.PendingResult pending = goAsync();
            WeatherRefreshManager.refresh(app, new Runnable() {
                @Override
                public void run() {
                    try {
                        WeatherWidgets.updateAll(app);
                        WeatherScheduler.afterFetch(app);
                    } finally {
                        pending.finish();
                    }
                }
            });
        }
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        super.onDeleted(context, appWidgetIds);
        if (appWidgetIds == null) return;
        for (int id : appWidgetIds) {
            WeatherWidgets.clearMode(context, id);
        }
        if (!WeatherScheduler.hasAnyWidget(context)) {
            WeatherScheduler.cancelAll(context);
        }
    }
}
