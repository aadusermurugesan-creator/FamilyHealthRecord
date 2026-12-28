package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.content.Context;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.AutoBackup;

/** The state of the automatic backup in words. */
final class BackupStatus {
    private BackupStatus() { }

    static void describe(Context context, Ui ui, LinearLayout card) {
        ui.strong(card, context.getString(R.string.automatic_backup));
        String name = AutoBackup.fileName(context);
        if (!name.isEmpty()) {
            ui.secondary(card, context.getString(AutoBackup.isFolder(context)
                    ? (AutoBackup.inDrive(context)
                            ? R.string.folder_line_drive : R.string.folder_line)
                    : (AutoBackup.inDrive(context)
                            ? R.string.file_line_drive : R.string.file_line), name));
        }
        String saved = AutoBackup.lastSaved(context);
        ui.secondary(card, saved.isEmpty() ? context.getString(R.string.nothing_saved)
                : context.getString(R.string.last_saved, saved));
        String error = AutoBackup.error(context);
        if (!error.isEmpty()) {
            ui.error(card, context.getString(R.string.last_attempt_failed, error));
        }
        if (AutoBackup.isPaused(context)) {
            ui.error(card, context.getString(R.string.paused_note));
        } else if (!saved.isEmpty() && AutoBackup.hasUnsavedChanges(context)) {
            ui.secondary(card, context.getString(R.string.newer_changes));
        }
        if (!saved.isEmpty() && AutoBackup.inDrive(context)) {
            ui.secondary(card, context.getString(R.string.drive_note));
        }
    }
}
