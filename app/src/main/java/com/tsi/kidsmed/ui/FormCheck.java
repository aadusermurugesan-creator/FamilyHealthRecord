package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.logic.Validator;
import android.graphics.Rect;
import android.widget.EditText;

/** Collects validation results, marking each invalid field and revealing the first one. */
final class FormCheck {
    private EditText first;
    private String message;

    FormCheck field(EditText edit, Validator.Problem problem) {
        return field(edit, Texts.problem(edit.getContext(), problem));
    }

    FormCheck field(EditText edit, String error) {
        Ui.showError(edit, error);
        if (error != null && first == null) {
            first = edit;
            message = error;
        }
        return this;
    }

    boolean ok() {
        if (first == null) {
            return true;
        }
        final EditText target = first;
        target.post(new Runnable() {
            @Override
            public void run() {
                if (target.isFocusable()) {
                    target.requestFocus();
                }
                target.requestRectangleOnScreen(
                        new Rect(0, 0, target.getWidth(), target.getHeight() * 2), false);
            }
        });
        target.announceForAccessibility(message);
        return false;
    }
}
