package com.tsi.kidsmed.reminder;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import com.tsi.kidsmed.Lang;
import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.logic.VoiceText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Speaks a short line when a dose is due, with the phone's own text-to-speech engine (no
 * internet permission is needed). The notification is always shown; this is the optional extra,
 * and it stays silent on silent or vibrate, under Do Not Disturb, or when the phone has no
 * voice for the app language. All state is touched on the main thread only.
 */
public final class VoiceAlert {
    private static final String PREFS = "app";
    private static final String KEY_ON = "voice_alerts";
    private static final String KEY_NAMES = "voice_names";
    /** A broadcast may only run about ten seconds, so a line must be done by then. */
    private static final long JOB_TIMEOUT_MS = 9000;
    private static final long IDLE_SHUTDOWN_MS = 20000;
    private static final float RATE = 0.85f;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Job> JOBS = new ArrayList<Job>();
    private static TextToSpeech engine;
    private static boolean ready;
    private static boolean starting;
    private static int counter;
    private static Context appContext;

    private VoiceAlert() { }

    private static final class Job {
        final String id;
        final String text;
        final Locale locale;
        final BroadcastReceiver.PendingResult result;
        boolean test;
        boolean done;
        boolean spoken;

        Job(String id, String text, Locale locale, BroadcastReceiver.PendingResult result) {
            this.id = id;
            this.text = text;
            this.locale = locale;
            this.result = result;
        }
    }

    public static boolean isOn(Context context) {
        return prefs(context).getBoolean(KEY_ON, false);
    }

    public static void setOn(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_ON, on).apply();
    }

    public static boolean includeNames(Context context) {
        return prefs(context).getBoolean(KEY_NAMES, false);
    }

    public static void setIncludeNames(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_NAMES, on).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Called from the dose alarm after the notification was posted. Holds the broadcast open
     * until the line was spoken (or the timeout), then finishes it. Does nothing when the
     * switch is off.
     */
    static void speakDue(Context context, Reminder reminder, BroadcastReceiver.PendingResult result) {
        Context app = context.getApplicationContext();
        if (!VoiceText.shouldSpeak(isOn(app), ringerNormal(app), interruptionsAllowed(app))) {
            finish(result);
            return;
        }
        Context words = Lang.wrap(app);
        String lang = Lang.chosen(app);
        if (lang.isEmpty()) {
            lang = Locale.getDefault().getLanguage();
        }
        String text = VoiceText.message(words.getString(R.string.voice_generic),
                words.getString(R.string.voice_named), reminder.childName, reminder.medicine,
                reminder.dose, includeNames(app), lang);
        enqueue(app, text, localeFor(lang), result, false);
    }

    /** The "Test voice" button: speaks a sample so that the user can check voice and volume. */
    public static void test(Context context) {
        Context app = context.getApplicationContext();
        Context words = Lang.wrap(app);
        String lang = Lang.chosen(app);
        if (lang.isEmpty()) {
            lang = Locale.getDefault().getLanguage();
        }
        enqueue(app, words.getString(R.string.voice_test), localeFor(lang), null, true);
    }

    private static Locale localeFor(String lang) {
        return "ta".equals(lang) ? new Locale("ta", "IN") : new Locale("en", "IN");
    }

    private static boolean ringerNormal(Context context) {
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        return audio == null || audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
    }

    private static boolean interruptionsAllowed(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || Build.VERSION.SDK_INT < 23) {
            return true;
        }
        int filter = manager.getCurrentInterruptionFilter();
        // 0 means unknown: do not block on it.
        return filter == NotificationManager.INTERRUPTION_FILTER_ALL
                || filter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
    }

    private static void enqueue(final Context app, final String text, final Locale locale,
            final BroadcastReceiver.PendingResult result, final boolean test) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                appContext = app;
                final Job job = new Job("voice" + (++counter), text, locale, result);
                job.test = test;
                JOBS.add(job);
                MAIN.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        complete(job);
                    }
                }, JOB_TIMEOUT_MS);
                MAIN.removeCallbacks(SHUTDOWN);
                if (ready) {
                    drain();
                } else if (!starting) {
                    start(app);
                }
            }
        });
    }

    private static void start(Context app) {
        starting = true;
        try {
            engine = new TextToSpeech(app, new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(final int status) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            starting = false;
                            if (status != TextToSpeech.SUCCESS || engine == null) {
                                Log.w("VoiceAlert", "No speech engine on this phone");
                                shutdown();
                                completeAll();
                                return;
                            }
                            ready = true;
                            engine.setSpeechRate(RATE);
                            engine.setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build());
                            engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                                @Override
                                public void onStart(String utteranceId) { }

                                @Override
                                public void onDone(String utteranceId) {
                                    completeById(utteranceId);
                                }

                                @Override
                                public void onError(String utteranceId) {
                                    completeById(utteranceId);
                                }
                            });
                            drain();
                        }
                    });
                }
            });
        } catch (RuntimeException e) {
            starting = false;
            Log.e("VoiceAlert", "Could not start speech", e);
            completeAll();
        }
    }

    /** Speaks every waiting line in order. A language without voice data is skipped. */
    private static void drain() {
        for (Job job : new ArrayList<Job>(JOBS)) {
            if (job.done || job.spoken) {
                continue;
            }
            int language = engine.setLanguage(job.locale);
            if (language == TextToSpeech.LANG_MISSING_DATA
                    || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w("VoiceAlert", "No voice for " + job.locale + "; notification only");
                if (job.test && appContext != null) {
                    android.widget.Toast.makeText(Lang.wrap(appContext),
                            R.string.voice_missing, android.widget.Toast.LENGTH_LONG).show();
                }
                complete(job);
                continue;
            }
            job.spoken = true;
            if (engine.speak(job.text, TextToSpeech.QUEUE_ADD, null, job.id)
                    != TextToSpeech.SUCCESS) {
                complete(job);
            }
        }
    }

    private static void completeById(final String id) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                for (Job job : new ArrayList<Job>(JOBS)) {
                    if (job.id.equals(id)) {
                        complete(job);
                    }
                }
            }
        });
    }

    private static void completeAll() {
        for (Job job : new ArrayList<Job>(JOBS)) {
            complete(job);
        }
    }

    private static void complete(Job job) {
        if (job.done) {
            return;
        }
        job.done = true;
        JOBS.remove(job);
        finish(job.result);
        if (JOBS.isEmpty()) {
            // Keep the engine for a moment in case another dose is due at the same time.
            MAIN.removeCallbacks(SHUTDOWN);
            MAIN.postDelayed(SHUTDOWN, IDLE_SHUTDOWN_MS);
        }
    }

    private static final Runnable SHUTDOWN = new Runnable() {
        @Override
        public void run() {
            if (JOBS.isEmpty()) {
                shutdown();
            }
        }
    };

    private static void shutdown() {
        ready = false;
        starting = false;
        if (engine != null) {
            try {
                engine.stop();
                engine.shutdown();
            } catch (RuntimeException e) {
                Log.w("VoiceAlert", "Speech engine did not shut down cleanly", e);
            }
            engine = null;
        }
    }

    private static void finish(BroadcastReceiver.PendingResult result) {
        if (result != null) {
            try {
                result.finish();
            } catch (IllegalStateException e) {
                // Already finished.
            }
        }
    }
}
