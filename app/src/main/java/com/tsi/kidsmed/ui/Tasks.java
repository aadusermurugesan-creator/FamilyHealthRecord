package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Lang;
import com.tsi.kidsmed.Texts;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Background work that outlives screen recreation. State lives here (not in an activity), and the
 * activity currently in front is told when a task ends. All fields are used on the main thread.
 */
final class Tasks {
    /** Work to run off the main thread. */
    interface Job {
        void run(Context context) throws Exception;
    }

    static final ExecutorService THUMBNAILS = Executors.newFixedThreadPool(2);
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Activity in front, or null. */
    static BaseActivity current;
    /** Non-null while a task that blocks the UI (backup, restore, photo import) is running. */
    static String busyMessage;

    private Tasks() { }

    /** Changes the text of the progress dialog while a blocking task runs (main thread). */
    static void setBusy(String message) {
        if (busyMessage != null) {
            busyMessage = message;
            if (current != null) {
                current.progressText(message);
            }
        }
    }

    /** Blocks the UI with a progress dialog; goHome reopens the first screen on success. */
    static void runBlocking(Context context, String busy, Job job, String success,
            String failure, boolean goHome) {
        busyMessage = busy;
        start(context.getApplicationContext(), job, success, failure, goHome);
    }

    private static void start(final Context context, final Job job, final String success,
            final String failure, final boolean goHome) {
        IO.execute(new Runnable() {
            @Override
            public void run() {
                String error = null;
                try {
                    job.run(context);
                } catch (Exception | OutOfMemoryError e) {
                    Log.e("Tasks", failure, e);
                    String detail = Texts.error(Lang.wrap(context), e);
                    error = failure + (detail.isEmpty() ? "" : " " + detail);
                }
                final String message = error != null ? error : success;
                final boolean ok = error == null;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        busyMessage = null;
                        if (message != null) {
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show();
                        }
                        if (current != null) {
                            current.onTaskFinished(ok && goHome);
                        }
                    }
                });
            }
        });
    }
}
