package com.tsi.kidsmed.ui;

import android.content.Context;

import com.tsi.kidsmed.logic.Words;

/** {@link Words} over the app's string resources, in the language the app is showing. */
final class AppWords implements Words {
    private final Context context;

    AppWords(Context context) {
        this.context = context;
    }

    @Override
    public String text(String key, Object... args) {
        int id = context.getResources().getIdentifier(key, "string", context.getPackageName());
        return context.getString(id, args);
    }

    @Override
    public String plural(String key, int count) {
        int id = context.getResources().getIdentifier(key, "plurals", context.getPackageName());
        return context.getResources().getQuantityString(id, count, count);
    }
}
