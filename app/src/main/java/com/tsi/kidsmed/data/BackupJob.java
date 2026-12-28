package com.tsi.kidsmed.data;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Runs the automatic backup after the app has gone to the background. */
public class BackupJob extends JobService {
    @Override
    public boolean onStartJob(final JobParameters parameters) {
        new Thread() {
            @Override
            public void run() {
                AutoBackup.Outcome outcome = AutoBackup.run(getApplicationContext(), false);
                jobFinished(parameters, outcome.retry);
            }
        }.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters parameters) {
        // The write continues on its thread; a later run finds it done or repeats it.
        return true;
    }
}
