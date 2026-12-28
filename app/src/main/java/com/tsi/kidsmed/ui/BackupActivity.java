package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.logic.BackupHeader;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.logic.Words;

import com.tsi.kidsmed.Texts;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.AutoBackup;
import com.tsi.kidsmed.data.BackupService;
import com.tsi.kidsmed.logic.BackupAge;
import com.tsi.kidsmed.logic.BackupCrypto;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.security.AppLock;

import java.util.Arrays;

/** Export to a password-protected file, or restore, through the system file picker. */
public class BackupActivity extends BaseActivity {
    private static final int REQUEST_EXPORT = 20;
    private static final int REQUEST_RESTORE = 21;
    private static final String PREFS = "app";
    private static final String LAST = "last_backup";

    /** Password chosen for the backup being made. Kept in memory only. */
    private static char[] exportPassword;
    /** Chosen backup whose password is still to be asked. */
    private static Uri protectedFile;
    /** Chosen older backup, ready to restore once it has been read. */
    private static Uri unprotectedFile;

    /** Set when opened from the welcome screen: go straight to the file picker. */
    static final String FROM_WELCOME = "from_welcome";
    /** Set when a version listed under automatic backup is to be restored. */
    static final String RESTORE_URI = "restore_uri";
    /** Whether automatic backup was already paused before this restore was started. */
    private static boolean pausedBefore;

    private AlertDialog passwordDialog;

    static String lastBackup(Context context) {
        return context.getSharedPreferences(PREFS, MODE_PRIVATE).getString(LAST, "");
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        boolean welcome = getIntent().getBooleanExtra(FROM_WELCOME, false);
        titles(welcome ? getString(R.string.restore_my_backup) : getString(R.string.backup_restore), null);
        if (state != null) {
            // Survives the app being closed while the file picker is open.
            pausedBefore = state.getBoolean("paused_before");
        }
        final String version = getIntent().getStringExtra(RESTORE_URI);
        if (version != null && state == null) {
            confirm(getString(R.string.replace_all_q), getString(R.string.replace_all_text),
                    getString(R.string.restore), new Runnable() {
                        @Override
                        public void run() {
                            // As for any restore: automatic backup waits until it is done.
                            pausedBefore = AutoBackup.isPaused(BackupActivity.this);
                            AutoBackup.setPaused(BackupActivity.this, true);
                            check(Uri.parse(version));
                        }
                    });
        }
        if (welcome && state == null) {
            if (repo.children().isEmpty()) {
                chooseBackup();
            } else {
                confirmRestore();
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("paused_before", pausedBefore);
    }

    private void confirmRestore() {
        confirm(getString(R.string.replace_all_q), getString(R.string.replace_all_text), getString(R.string.choose_file), new Runnable() {
                    @Override
                    public void run() {
                        chooseBackup();
                    }
                });
    }

    private void chooseBackup() {
        // The automatic backup file may be the one to restore: it must not be replaced now.
        pausedBefore = AutoBackup.isPaused(this);
        AutoBackup.setPaused(this, true);
        // Some file apps do not label these files consistently.
        pick(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), REQUEST_RESTORE);
    }

    /** After restoring on a fresh install, the welcome screen is left behind. */
    private boolean leaveWelcome() {
        if (!getIntent().getBooleanExtra(FROM_WELCOME, false) || !WelcomeActivity.seen(this)) {
            return false;
        }
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        return true;
    }

    @Override
    void onTaskFinished(boolean goHome) {
        if (goHome && Tasks.busyMessage == null && leaveWelcome()) {
            return;
        }
        super.onTaskFinished(goHome);
    }

    @Override
    void refresh() {
        if (Tasks.busyMessage == null && leaveWelcome()) {
            return;
        }
        content.removeAllViews();
        // Header: "Your records are safe" only after a verified backup in the last 30 days.
        if (!getIntent().getBooleanExtra(FROM_WELCOME, false)) {
            BackupHeader state = BackupHeader.of(lastBackup(this), AutoBackup.savedAt(this),
                    AutoBackup.isSetUp(this)
                            && (!AutoBackup.error(this).isEmpty() || !AutoBackup.hasAccess(this)),
                    System.currentTimeMillis(), java.util.TimeZone.getDefault());
            Words words = new AppWords(this);
            String shown = state.time.isEmpty() ? ""
                    : MedicinePlanner.display(state.time, android.text.format.DateFormat
                            .is24HourFormat(this));
            titles(state.title(words), state.line(words, shown));
        }
        // A fresh install has nothing to back up: offer only the restore.
        if (!getIntent().getBooleanExtra(FROM_WELCOME, false)) {
            LinearLayout warning = ui.banner(content, false);
            ui.strong(warning, getString(R.string.backup_password_warning));
            ui.section(content, getString(R.string.back_up));
            LinearLayout backup = ui.card(content, (View.OnClickListener) null);
            ui.body(backup, getString(R.string.backup_one_file));
            long days = BackupAge.days(lastBackup(this), Dates.today());
            ui.secondary(backup, days < 0 ? getString(R.string.no_backup_made) : days == 0
                    ? getString(R.string.last_backup_today)
                    : Texts.plural(this, R.plurals.last_backup_days_ago, (int) days));
            ui.primary(backup, getString(R.string.create_backup), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    choosePassword();
                }
            });
        }
        ui.section(content, getString(R.string.restore));
        LinearLayout restore = ui.card(content, (View.OnClickListener) null);
        ui.body(restore, getString(R.string.restore_note));
        ui.destructive(restore, getString(R.string.restore_from_backup), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmRestore();
            }
        });
        if (!getIntent().getBooleanExtra(FROM_WELCOME, false)) {
            ui.section(content, getString(R.string.automatic_backup));
            LinearLayout auto = ui.card(content, AutoBackup.error(this).isEmpty()
                    ? R.drawable.bg_card_static : R.drawable.bg_card_alert);
            if (AutoBackup.isSetUp(this)) {
                BackupStatus.describe(this, ui, auto);
            } else {
                ui.body(auto, getString(R.string.auto_intro_short));
            }
            ui.secondaryButton(auto, AutoBackup.isSetUp(this) ? getString(R.string.open_auto_backup)
                    : getString(R.string.set_up_auto_backup), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(BackupActivity.this, AutoBackupActivity.class));
                }
            });
        }
        if (protectedFile != null) {
            askPassword(protectedFile);
        } else if (unprotectedFile != null && Tasks.busyMessage == null) {
            Uri uri = unprotectedFile;
            unprotectedFile = null;
            restore(uri, null);
            showProgress();
        }
    }

    private void choosePassword() {
        LinearLayout form = dialogForm();
        ui.body(form, getString(R.string.forget_password_warning));
        final EditText first = passwordField(form,
                getString(R.string.password_min, BackupCrypto.MIN_PASSWORD));
        final EditText repeat = passwordField(form, getString(R.string.repeat_password));
        passwordDialog = dialog(getString(R.string.protect_backup), form, getString(R.string.choose_where));
        // Set after show() so that a mistake keeps the dialog open.
        passwordDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String password = first.getText().toString();
                        boolean valid = new FormCheck()
                                .field(first, password.length() < BackupCrypto.MIN_PASSWORD
                                        ? getString(R.string.use_at_least, BackupCrypto.MIN_PASSWORD) : null)
                                .field(repeat, password.equals(repeat.getText().toString())
                                        ? null : getString(R.string.passwords_differ))
                                .ok();
                        if (!valid) {
                            return;
                        }
                        passwordDialog.dismiss();
                        exportPassword = password.toCharArray();
                        pick(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .setType("application/octet-stream")
                                .putExtra(Intent.EXTRA_TITLE, "FamilyHealthRecord-"
                                        + Dates.today() + ".fhrbackup"), REQUEST_EXPORT);
                    }
                });
    }

    private void askPassword(final Uri uri) {
        if (passwordDialog != null && passwordDialog.isShowing()) {
            return;
        }
        LinearLayout form = dialogForm();
        final EditText password = passwordField(form, getString(R.string.backup_password));
        passwordDialog = dialog(getString(R.string.backup_protected), form, getString(R.string.restore));
        passwordDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (password.getText().length() == 0) {
                            Ui.showError(password, getString(R.string.enter_password));
                            return;
                        }
                        protectedFile = null;
                        passwordDialog.dismiss();
                        restore(uri, password.getText().toString().toCharArray());
                        showProgress();
                    }
                });
        passwordDialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        protectedFile = null;
                        passwordDialog.dismiss();
                        AutoBackup.setPaused(BackupActivity.this, pausedBefore);
                    }
                });
    }

    private LinearLayout dialogForm() {
        LinearLayout form = ui.column();
        int pad = ui.size(R.dimen.space_xl);
        form.setPadding(pad, 0, pad, 0);
        return form;
    }

    private EditText passwordField(LinearLayout form, String label) {
        EditText field = ui.field(form, label, InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD, "");
        // Passwords are never kept in saved screen state.
        field.setSaveEnabled(false);
        return field;
    }

    private AlertDialog dialog(String title, View form, String action) {
        AlertDialog dialog = new SecureBuilder(this)
                .setTitle(title)
                .setView(form)
                .setCancelable(false)
                .setPositiveButton(action, null)
                .setNegativeButton(getString(R.string.cancel), null)
                .create();
        if (AppLock.isEnabled(this)) {
            dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
        dialog.show();
        return dialog;
    }

    @Override
    protected void onDestroy() {
        if (passwordDialog != null) {
            passwordDialog.dismiss();
        }
        super.onDestroy();
    }

    private void pick(Intent intent, int request) {
        if (!openOutside(intent.addCategory(Intent.CATEGORY_OPENABLE), request)) {
            toast(getString(R.string.no_file_picker));
            if (request == REQUEST_RESTORE) {
                AutoBackup.setPaused(this, pausedBefore);
            }
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (request == REQUEST_EXPORT) {
            char[] password = exportPassword;
            exportPassword = null;
            if (uri == null) {
                return;
            }
            if (password == null) {
                // The app was closed while the file picker was open.
                BackupService.abandon(this, uri);
                toast(getString(R.string.create_again));
                return;
            }
            export(uri, password);
        } else if (request == REQUEST_RESTORE) {
            if (uri != null) {
                check(uri);
            } else {
                AutoBackup.setPaused(this, pausedBefore);
            }
        }
    }

    private void export(final Uri uri, final char[] password) {
        Tasks.runBlocking(this, getString(R.string.creating_backup), new Tasks.Job() {
            @Override
            public void run(Context context) throws Exception {
                try {
                    BackupService.export(context, uri, password);
                } finally {
                    Arrays.fill(password, '\0');
                }
                context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString(LAST, Dates.today()).commit();
            }
        }, getString(R.string.backup_saved), getString(R.string.backup_failed), false);
    }

    /** Older backups restore directly; protected ones ask for the password first. */
    private void check(final Uri uri) {
        Tasks.runBlocking(this, getString(R.string.reading_backup), new Tasks.Job() {
            @Override
            public void run(Context context) throws Exception {
                final boolean needed = BackupService.needsPassword(context, uri);
                Tasks.MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        // Runs before the task's own completion, which refreshes the screen.
                        if (needed) {
                            protectedFile = uri;
                        } else {
                            unprotectedFile = uri;
                        }
                    }
                });
            }
        }, null, getString(R.string.read_failed), false);
    }

    private void restore(final Uri uri, final char[] password) {
        Tasks.runBlocking(this, getString(R.string.restoring), new Tasks.Job() {
            @Override
            public void run(Context context) throws Exception {
                AutoBackup.setPaused(context, true);
                try {
                    BackupService.restore(context, uri, password);
                } finally {
                    if (password != null) {
                        Arrays.fill(password, '\0');
                    }
                }
                AutoBackup.changed(context);
                context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putBoolean("welcome_seen", true).commit();
                // Ids now refer to the restored data: nothing may stay chosen by id.
                AppLock.setEmergencyChild(context, 0);
                MedicineReminders.forgetShown(context);
                ((android.app.NotificationManager)
                        context.getSystemService(Context.NOTIFICATION_SERVICE)).cancelAll();
                // Alarms are only touched once the new data is in place.
                try {
                    Reminders.rescheduleAll(context);
                } catch (RuntimeException e) {
                    // The restore succeeded; reminders are re-armed at the next app start.
                    Log.e("Backup", "Could not reschedule reminders", e);
                }
            }
        }, getString(R.string.data_restored), getString(R.string.restore_failed), true);
    }
}
