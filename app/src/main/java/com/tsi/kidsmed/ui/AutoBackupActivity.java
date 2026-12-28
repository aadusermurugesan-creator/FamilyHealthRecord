package com.tsi.kidsmed.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.AutoBackup;
import com.tsi.kidsmed.data.BackupService;
import com.tsi.kidsmed.logic.BackupCrypto;

import java.util.Arrays;
import java.util.List;

/** Sets up, shows and turns off the automatic backup file. */
public class AutoBackupActivity extends BaseActivity {
    private static final int REQUEST_FILE = 30;

    /** Kept in memory only while the file picker is open. */
    private static char[] setupPassword;

    private boolean changing;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.automatic_backup), null);
    }

    @Override
    void refresh() {
        content.removeAllViews();
        ui.inputs.clear();
        if (AutoBackup.isSetUp(this) && !changing) {
            showStatus();
        } else {
            showSetup();
        }
    }

    private void showStatus() {
        LinearLayout card = ui.card(content, AutoBackup.error(this).isEmpty()
                ? R.drawable.bg_card_static : R.drawable.bg_card_alert);
        BackupStatus.describe(this, ui, card);
        showVersions();
        ui.primary(content, getString(R.string.back_up_now), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (AutoBackup.isPaused(AutoBackupActivity.this)) {
                    confirm(getString(R.string.replace_file_q), getString(R.string.paused_replace_text), getString(R.string.replace), new Runnable() {
                                @Override
                                public void run() {
                                    backUpNow();
                                    showProgress();
                                }
                            });
                } else {
                    backUpNow();
                    showProgress();
                }
            }
        });
        ui.secondaryButton(content, getString(R.string.change_file_password), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                changing = true;
                refresh();
            }
        });
        ui.destructive(content, getString(R.string.turn_off_auto), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm(getString(R.string.turn_off_auto_q), getString(R.string.file_kept), getString(R.string.turn_off), new Runnable() {
                            @Override
                            public void run() {
                                // Waits for a backup in progress, so not on the main thread.
                                Tasks.runBlocking(AutoBackupActivity.this, getString(R.string.turning_off),
                                        new Tasks.Job() {
                                            @Override
                                            public void run(Context context) {
                                                AutoBackup.turnOff(context);
                                            }
                                        }, getString(R.string.auto_off),
                                        getString(R.string.turn_off_failed), false);
                                showProgress();
                            }
                        });
            }
        });
    }

    /** The saved versions as remembered after the last backup; no storage call is made here. */
    private void showVersions() {
        if (!AutoBackup.isFolder(this)) {
            ui.secondary(content, getString(R.string.legacy_backup_note));
            return;
        }
        ui.section(content, getString(R.string.versions_title));
        List<AutoBackup.Version> versions = AutoBackup.versions(this);
        if (versions.isEmpty()) {
            ui.secondary(content, getString(R.string.no_versions_yet));
        }
        for (final AutoBackup.Version version : versions) {
            LinearLayout card = ui.card(content, (View.OnClickListener) null);
            ui.strong(card, getString(R.string.version_line, version.stamp(), size(version.size)));
            ui.secondaryButton(card, getString(R.string.restore_version),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            startActivity(new Intent(AutoBackupActivity.this, BackupActivity.class)
                                    .putExtra(BackupActivity.RESTORE_URI,
                                            version.uri().toString()));
                        }
                    });
        }
    }

    private String size(long bytes) {
        return bytes >= 1024 * 1024
                ? getString(R.string.size_mb, bytes / 1048576.0)
                : getString(R.string.size_kb, (int) Math.max(1, bytes / 1024));
    }

    private void showSetup() {
        LinearLayout intro = ui.card(content, (View.OnClickListener) null);
        ui.body(intro, getString(R.string.auto_intro));
        ui.secondary(intro, getString(R.string.auto_no_signin));
        LinearLayout warning = ui.banner(content, false);
        ui.strong(warning, getString(R.string.auto_password_warning));
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        final EditText first = password(form,
                getString(R.string.backup_password_min, BackupCrypto.MIN_PASSWORD));
        final EditText repeat = password(form, getString(R.string.repeat_password));
        ui.primary(content, getString(R.string.choose_folder), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String password = first.getText().toString();
                boolean valid = new FormCheck()
                        .field(first, password.length() < BackupCrypto.MIN_PASSWORD
                                ? getString(R.string.use_at_least, BackupCrypto.MIN_PASSWORD)
                                : null)
                        .field(repeat, password.equals(repeat.getText().toString())
                                ? null : getString(R.string.passwords_differ))
                        .ok();
                if (!valid) {
                    return;
                }
                setupPassword = password.toCharArray();
                Intent create = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                if (!openOutside(create, REQUEST_FILE)) {
                    toast(getString(R.string.no_file_picker));
                }
            }
        });
        ui.textButton(content, AutoBackup.isSetUp(this) ? getString(R.string.cancel) : getString(R.string.not_now),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (changing) {
                            changing = false;
                            refresh();
                        } else {
                            finish();
                        }
                    }
                });
    }

    private EditText password(LinearLayout form, String label) {
        EditText field = ui.field(form, label, InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD, "");
        field.setSaveEnabled(false);
        return field;
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQUEST_FILE) {
            return;
        }
        final char[] password = setupPassword;
        setupPassword = null;
        final Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) {
            return;
        }
        if (password == null) {
            // The app was closed while the picker was open.
            toast(getString(R.string.set_up_again));
            return;
        }
        changing = false;
        Tasks.runBlocking(this, getString(R.string.setting_up), new Tasks.Job() {
            @Override
            public void run(Context context) throws Exception {
                try {
                    AutoBackup.setUpFolder(context, uri, password);
                } finally {
                    Arrays.fill(password, '\0');
                }
                report(context, AutoBackup.run(context, true));
            }
        }, null, getString(R.string.setup_failed), false);
    }

    private void backUpNow() {
        Tasks.runBlocking(this, getString(R.string.backing_up), new Tasks.Job() {
            @Override
            public void run(Context context) {
                report(context, AutoBackup.run(context, true));
            }
        }, null, getString(R.string.backup_failed), false);
    }

    private static void report(final Context context, final AutoBackup.Outcome outcome) {
        Tasks.MAIN.post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
