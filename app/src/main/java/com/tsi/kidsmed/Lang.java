package com.tsi.kidsmed;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/**
 * The language chosen inside the app: "" (same as the phone), "en" or "ta". Android 7 has no
 * per-app language setting, so every screen, receiver and background task wraps its context.
 */
public final class Lang {
    private static final String PREFS = "app";
    private static final String KEY = "language";

    private Lang() { }

    public static String chosen(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
    }

    public static void choose(Context context, String tag) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, tag).commit();
    }

    /** A context whose resources are in the chosen language. */
    public static Context wrap(Context base) {
        String tag = chosen(base);
        if (tag.isEmpty()) {
            return base;
        }
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(tag));
        return base.createConfigurationContext(config);
    }
}
