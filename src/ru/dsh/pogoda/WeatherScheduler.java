package ru.dsh.pogoda;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** Schedules reliable background refreshes and short retries after errors. */
public final class WeatherScheduler {
    private WeatherScheduler() {}

    public static final int JOB_PERIODIC = 7100;
    public static final int JOB_RETRY = 7101;
    public static final int JOB_INITIAL = 7102;
    public static final long PERIOD_MS = 30L * 60L * 1000L;
    public static final long RETRY_DELAY_MS = 5L * 60L * 1000L;
    public static final long AUTO_FETCH_MIN_INTERVAL_MS = 10L * 60L * 1000L;
    private static final int ALARM_REQUEST_CODE = 7200;
    private static final String PREF_ALARM_DUE = "alarm_due";

    public static boolean hasAnyWidget(Context context) {
        Context app = context.getApplicationContext();
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        int[] full = manager.getAppWidgetIds(
                new ComponentName(app, WeatherWidgetProvider.class));
        int[] compact = manager.getAppWidgetIds(
                new ComponentName(app, WeatherWidgetProviderCompact.class));
        return (full != null && full.length > 0)
                || (compact != null && compact.length > 0);
    }

    public static void ensurePeriodic(Context context) {
        ensurePeriodicJob(context);
        ensureAlarmIfNeeded(context);
    }

    private static void ensurePeriodicJob(Context context) {
        try {
            Context app = context.getApplicationContext();
            if (!hasAnyWidget(app)) return;
            JobScheduler scheduler = app.getSystemService(JobScheduler.class);
            if (scheduler == null) return;
            if (scheduler.getPendingJob(JOB_PERIODIC) != null) return;
            JobInfo job = new JobInfo.Builder(
                    JOB_PERIODIC, new ComponentName(app, WeatherJobService.class))
                    .setPeriodic(PERIOD_MS)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            scheduler.schedule(job);
        } catch (Exception ignored) {
        }
    }

    private static void ensureAlarmIfNeeded(Context context) {
        try {
            Context app = context.getApplicationContext();
            if (!hasAnyWidget(app)) {
                cancelAlarm(app);
                return;
            }
            long now = System.currentTimeMillis();
            long due = app.getSharedPreferences(
                    WeatherRepository.PREFS, Context.MODE_PRIVATE)
                    .getLong(PREF_ALARM_DUE, 0L);
            if (due > now + 60_000L) return;
            scheduleAlarm(app, now + PERIOD_MS);
        } catch (Exception ignored) {
        }
    }

    /** Re-arm the wake-up alarm unconditionally. */
    public static void rescheduleAlarm(Context context) {
        try {
            Context app = context.getApplicationContext();
            if (!hasAnyWidget(app)) {
                cancelAlarm(app);
                return;
            }
            scheduleAlarm(app, System.currentTimeMillis() + PERIOD_MS);
        } catch (Exception ignored) {
        }
    }

    private static void scheduleAlarm(Context context, long triggerAt) {
        Context app = context.getApplicationContext();
        AlarmManager manager = app.getSystemService(AlarmManager.class);
        if (manager == null) return;
        manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerAt, alarmIntent(app));
        app.getSharedPreferences(WeatherRepository.PREFS, Context.MODE_PRIVATE)
                .edit().putLong(PREF_ALARM_DUE, triggerAt).apply();
    }

    private static PendingIntent alarmIntent(Context context) {
        Intent intent = new Intent(context, WeatherAlarmReceiver.class);
        intent.setAction(WeatherAlarmReceiver.ACTION_ALARM);
        return PendingIntent.getBroadcast(context, ALARM_REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void cancelAlarm(Context context) {
        try {
            Context app = context.getApplicationContext();
            AlarmManager manager = app.getSystemService(AlarmManager.class);
            if (manager != null) manager.cancel(alarmIntent(app));
            app.getSharedPreferences(WeatherRepository.PREFS, Context.MODE_PRIVATE)
                    .edit().remove(PREF_ALARM_DUE).apply();
        } catch (Exception ignored) {
        }
    }

    public static void scheduleInitialRefresh(Context context) {
        try {
            Context app = context.getApplicationContext();
            if (!hasAnyWidget(app)) return;
            JobScheduler scheduler = app.getSystemService(JobScheduler.class);
            if (scheduler == null) return;
            if (scheduler.getPendingJob(JOB_INITIAL) != null) return;
            JobInfo job = new JobInfo.Builder(
                    JOB_INITIAL, new ComponentName(app, WeatherJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build();
            scheduler.schedule(job);
        } catch (Exception ignored) {
        }
    }

    public static void scheduleRetry(Context context) {
        try {
            Context app = context.getApplicationContext();
            JobScheduler scheduler = app.getSystemService(JobScheduler.class);
            if (scheduler == null) return;
            if (scheduler.getPendingJob(JOB_RETRY) != null) return;
            JobInfo job = new JobInfo.Builder(
                    JOB_RETRY, new ComponentName(app, WeatherJobService.class))
                    .setMinimumLatency(RETRY_DELAY_MS)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build();
            scheduler.schedule(job);
        } catch (Exception ignored) {
        }
    }

    public static void cancelRetry(Context context) {
        try {
            JobScheduler scheduler = context.getApplicationContext()
                    .getSystemService(JobScheduler.class);
            if (scheduler != null) scheduler.cancel(JOB_RETRY);
        } catch (Exception ignored) {
        }
    }

    public static void cancelAll(Context context) {
        try {
            Context app = context.getApplicationContext();
            JobScheduler scheduler = app.getSystemService(JobScheduler.class);
            if (scheduler != null) {
                scheduler.cancel(JOB_PERIODIC);
                scheduler.cancel(JOB_RETRY);
                scheduler.cancel(JOB_INITIAL);
            }
        } catch (Exception ignored) {
        }
        cancelAlarm(context);
    }

    /** Called after every fetch; schedules a quick retry when Yandex could not be read. */
    public static void afterFetch(Context context) {
        if (WeatherRepository.getLastError(context) != null) {
            scheduleRetry(context);
        } else {
            cancelRetry(context);
        }
    }
}
