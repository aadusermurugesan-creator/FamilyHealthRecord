package com.tsi.kidsmed.ui;

import android.view.View;
import android.view.WindowInsets;

/**
 * Keeps screen content clear of the status bar, navigation bar, display cut-out and keyboard.
 *
 * Android 15 and later (targetSdk 35+) draws every app edge to edge, so content would sit under
 * the system bars unless the app pads itself. Below that the system already insets the window,
 * so the insets seen here are zero and this class changes nothing.
 */
final class Insets {

    private Insets() {
    }

    /** Pads {@code root} by the system insets every time they change. */
    @SuppressWarnings("deprecation") // getSystemWindowInset* works on every API level used here
    static void apply(final View root) {
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(left + insets.getSystemWindowInsetLeft(),
                        top + insets.getSystemWindowInsetTop(),
                        right + insets.getSystemWindowInsetRight(),
                        bottom + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        root.requestApplyInsets();
    }
}
