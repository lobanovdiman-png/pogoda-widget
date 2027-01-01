package ru.dsh.pogoda;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After reboot or app update, make sure the widget keeps refreshing. */
public class WeatherLifecycleReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Context app = context.getApplicationContext();
            WeatherScheduler.ensurePeriodic(app);
            WeatherScheduler.rescheduleAlarm(app);
            WeatherScheduler.scheduleInitialRefresh(app);
        }
    }
}
