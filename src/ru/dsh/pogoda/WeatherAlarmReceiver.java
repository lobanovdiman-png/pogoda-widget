package ru.dsh.pogoda;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wake-up alarm that updates the widgets even when the device is idle. */
public class WeatherAlarmReceiver extends BroadcastReceiver {
    static final String ACTION_ALARM = "ru.dsh.pogoda.action.ALARM_REFRESH";

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        if (!WeatherScheduler.hasAnyWidget(app)) {
            WeatherScheduler.cancelAll(app);
            return;
        }

        // Keep the chain alive even if this fetch is slow or the process dies.
        WeatherScheduler.rescheduleAlarm(app);

        long last = WeatherRepository.getLastAttempt(app);
        if (last > 0
                && System.currentTimeMillis() - last
                < WeatherScheduler.AUTO_FETCH_MIN_INTERVAL_MS) {
            WeatherWidgets.updateAll(app);
            return;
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
