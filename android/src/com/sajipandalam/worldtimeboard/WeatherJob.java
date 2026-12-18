package com.sajipandalam.worldtimeboard;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;

/** Gets the weather as soon as there is a network, and tries again later if that fails. */
public class WeatherJob extends JobService {
    private static final int ID = 1;

    static void schedule(Context context) {
        JobScheduler jobs = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        for (JobInfo j : jobs.getAllPendingJobs()) if (j.getId() == ID) return;
        jobs.schedule(new JobInfo.Builder(ID, new ComponentName(context, WeatherJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    @Override public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override public void run() {
                boolean again = false;
                try {
                    Store.refresh(WeatherJob.this);
                } catch (Exception e) {
                    Log.w("WorldTimeBoard", "weather", e);
                    again = true;
                }
                jobFinished(params, again);
                if (!again) BoardWidget.updateAll(WeatherJob.this);
            }
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
