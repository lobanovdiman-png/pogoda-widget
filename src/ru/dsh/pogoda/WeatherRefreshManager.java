package ru.dsh.pogoda;

import android.content.Context;

import java.util.concurrent.atomic.AtomicBoolean;

/** Runs at most one network refresh at a time and updates the cache. */
public final class WeatherRefreshManager {
    private WeatherRefreshManager() {}

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);

    public static void refresh(final Context context, final Runnable onDone) {
        if (!RUNNING.compareAndSet(false, true)) {
            if (onDone != null) onDone.run();
            return;
        }

        final Context app = context.getApplicationContext();
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    WeatherRepository.fetchAndStore(app);
                } catch (Throwable t) {
                    WeatherRepository.storeError(app, "Ошибка обновления");
                } finally {
                    RUNNING.set(false);
                    if (onDone != null) onDone.run();
                }
            }
        }, "pogoda-refresh");
        thread.start();
    }
}
