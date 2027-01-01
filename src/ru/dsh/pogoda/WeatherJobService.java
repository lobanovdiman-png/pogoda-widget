package ru.dsh.pogoda;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;

/** Background refresh used for scheduled updates, package updates and retries. */
public class WeatherJobService extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context app = getApplicationContext();
        final int jobId = params.getJobId();

        // Avoid two network requests in quick succession when both the widget
        // period and the JobScheduler period fire.
        if (jobId == WeatherScheduler.JOB_PERIODIC) {
            long last = WeatherRepository.getLastAttempt(app);
            if (last > 0
                    && System.currentTimeMillis() - last
                    < WeatherScheduler.AUTO_FETCH_MIN_INTERVAL_MS) {
                WeatherWidgets.updateAll(app);
                jobFinished(params, false);
                return true;
            }
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                WeatherRepository.fetchAndStore(app);
                WeatherWidgets.updateAll(app);
                boolean error = WeatherRepository.getLastError(app) != null;
                if (!error) {
                    WeatherScheduler.cancelRetry(app);
                } else if (jobId != WeatherScheduler.JOB_RETRY) {
                    WeatherScheduler.scheduleRetry(app);
                }
                jobFinished(params, false);
            }
        }, "weather-job").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
