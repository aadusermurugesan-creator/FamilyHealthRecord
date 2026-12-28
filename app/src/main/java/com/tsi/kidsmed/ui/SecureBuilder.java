package com.tsi.kidsmed.ui;

import android.app.AlertDialog;
import android.content.Context;

/** An AlertDialog builder whose dialog blocks screenshots while app lock is on. */
final class SecureBuilder extends AlertDialog.Builder {
    SecureBuilder(Context context) {
        super(context);
    }

    @Override
    public AlertDialog show() {
        AlertDialog dialog = create();
        Ui.secure(getContext(), dialog);
        dialog.show();
        return dialog;
    }
}
