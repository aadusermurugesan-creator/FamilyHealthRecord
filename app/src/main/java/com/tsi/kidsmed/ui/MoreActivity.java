package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Lang;
import java.util.Arrays;
import com.tsi.kidsmed.reminder.Reminders;
import android.content.DialogInterface;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.AutoBackup;

/** Other tools and information about where data is kept. */
public class MoreActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.nav_more), null);
    }

    /** Built again on every return, so the automatic backup status is never out of date. */
    @Override
    void refresh() {
        content.removeAllViews();
        ui.section(content, getString(R.string.more_daily));
        item(R.color.type_visit, R.drawable.ic_bell, getString(R.string.medicine_reminders),
                getString(R.string.times_set), ReminderListActivity.class);
        item(R.color.type_visit, R.drawable.ic_check, getString(R.string.dose_history),
                getString(R.string.dose_history_detail), DoseHistoryActivity.class);
        item(R.color.type_vaccine, R.drawable.ic_vaccine, getString(R.string.vaccination_tracker),
                getString(R.string.next_history), VaccinationListActivity.class);
        ui.section(content, getString(R.string.more_family));
        item(R.color.type_record, R.drawable.ic_person, getString(R.string.family_members),
                getString(R.string.family_members_detail), FamilyListActivity.class);
        item(R.color.type_record, R.drawable.ic_search, getString(R.string.search),
                getString(R.string.find_records), SearchActivity.class);
        item(R.color.type_purchase, R.drawable.ic_share, getString(R.string.share_doctor),
                getString(R.string.make_pdf), ShareActivity.class);
        ui.section(content, getString(R.string.more_data));
        if (AutoBackup.isSetUp(this)) {
            // Status of the automatic backup: last saved, errors, pause.
            boolean problem = !AutoBackup.error(this).isEmpty() || AutoBackup.isPaused(this);
            LinearLayout status = ui.card(content,
                    problem ? R.drawable.bg_card_alert : R.drawable.bg_card_static);
            BackupStatus.describe(this, ui, status);
            ui.textButton(status, getString(R.string.open), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MoreActivity.this, AutoBackupActivity.class));
                }
            });
        }
        item(0, R.drawable.ic_shield, getString(R.string.app_lock),
                getString(R.string.protect_pin), AppLockActivity.class);
        item(0, R.drawable.ic_backup, getString(R.string.backup_restore),
                getString(R.string.password_copy), BackupActivity.class);
        item(0, R.drawable.ic_backup, getString(R.string.automatic_backup),
                getString(R.string.to_drive), AutoBackupActivity.class);
        ui.section(content, getString(R.string.more_app));
        ui.row(content, R.color.type_purchase, R.drawable.ic_more, getString(R.string.language),
                getString(R.string.language_detail),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseLanguage();
                    }
                });
        item(0, R.drawable.ic_shield, getString(R.string.about_item),
                getString(R.string.about_item_detail), AboutActivity.class);
        ui.section(content, getString(R.string.your_data));
        LinearLayout about = ui.card(content, (View.OnClickListener) null);
        ui.body(about, getString(R.string.data_location));
        ui.secondary(about, getString(R.string.version_note));
    }

    /** Restarts the screens so that everything is drawn again in the new language. */
    private void chooseLanguage() {
        final String[] tags = {"", "en", "ta"};
        // Each language is named in itself, so that it can be found from any language.
        String[] names = {getString(R.string.language_phone), "English", "தமிழ்"};
        new SecureBuilder(this)
                .setTitle(getString(R.string.language))
                .setSingleChoiceItems(names, Arrays.asList(tags).indexOf(Lang.chosen(this)),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                dialog.dismiss();
                                if (tags[which].equals(Lang.chosen(MoreActivity.this))) {
                                    return;
                                }
                                Lang.choose(MoreActivity.this, tags[which]);
                                // Pending reminders and channels pick up the new words.
                                Reminders.rescheduleAll(MoreActivity.this);
                                startActivity(new Intent(MoreActivity.this, MainActivity.class)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                            }
                        })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    @Override
    int tab() {
        return 3;
    }

    private void item(int typeColor, int icon, String title, String detail,
            final Class<?> screen) {
        ui.row(content, typeColor, icon, title, detail, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MoreActivity.this, screen));
            }
        });
    }
}
