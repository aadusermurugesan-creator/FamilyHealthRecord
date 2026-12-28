package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.logic.FrequencyChips;
import com.tsi.kidsmed.logic.ReminderSync;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.logic.Validator;
import com.tsi.kidsmed.logic.HeaderText;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.PrescriptionFill;
import com.tsi.kidsmed.logic.PrescriptionParser;

import java.util.ArrayList;
import java.util.List;

/** Records a medicine as prescribed. The app never suggests medicines or doses. */
public class MedicineFormActivity extends BaseActivity {
    private static final String[] TYPES = {"Tablet", "Syrup", "Drops", "Injection", "Other"};

    private Medicine medicine;
    private EditText name, purpose, tamilNote, dose, frequency, days, notes;
    private Spinner type;
    private CheckBox bought;
    private android.widget.Switch remind;
    private TextView[] chips;
    private TextView readNote;
    private static final int PICK_PRESCRIPTION = 4711;

    static String summary(Context context, Medicine m) {
        StringBuilder text = new StringBuilder();
        append(context, text, R.string.for_line, m.purpose);
        append(context, text, R.string.tamil_note_line, m.tamilNote);
        append(context, text, R.string.dose_line, m.dose);
        append(context, text, R.string.frequency_line, m.frequency);
        append(context, text, R.string.duration_line, m.days);
        return text.toString();
    }

    private static void append(Context context, StringBuilder text, int line, String value) {
        if (!value.isEmpty()) {
            text.append(text.length() > 0 ? "\n" : "").append(context.getString(line, value));
        }
    }


    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        long id = extra(ID);
        medicine = id == 0 ? new Medicine() : repo.medicine(id);
        Visit visit = medicine == null ? null
                : repo.visit(id == 0 ? extra(VISIT_ID) : medicine.visitId);
        Child child = visit == null ? null : repo.child(visit.childId);
        if (child == null) {
            finish();
            return;
        }
        medicine.visitId = visit.id;
        // Header: "Add a medicine" and who it is for, with the visit date when there is one.
        titles(id == 0 ? getString(R.string.add_medicine_title)
                        : getString(R.string.edit_medicine),
                HeaderText.addMedicineLine(new AppWords(this), child.name,
                        visit.date.isEmpty() ? "" : Dates.display(visit.date)));
        final List<Avoid> avoid = repo.avoidList(child.id);
        // A compact reminder of what must not be given, above the form.
        ui.allergyPill(content, child.allergies, avoid);
        if (id == 0) {
            addPrescriptionReader();
        }
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        name = ui.field(form, getString(R.string.medicine_name_required), Ui.TEXT, medicine.name);
        final TextView warning = ui.error(form, "");
        // Quick fill: only copies what the doctor prescribed into the fields below.
        final String[] labels = {getString(R.string.chip_once_daily),
                getString(R.string.chip_twice_daily), getString(R.string.chip_after_food),
                getString(R.string.chip_days_5), getString(R.string.chip_days_7),
                getString(R.string.chip_ongoing)};
        final String[] often = {labels[0], labels[1], labels[2]};
        final String[] howLong = {labels[3], labels[4], labels[5]};
        chips = new TextView[labels.length];
        ui.section(form, getString(R.string.how_often));
        TextView[] first = ui.toggleChips(form, often, new boolean[often.length],
                chipListener(labels, 0));
        ui.section(form, getString(R.string.for_how_long));
        TextView[] second = ui.toggleChips(form, howLong, new boolean[howLong.length],
                chipListener(labels, 3));
        System.arraycopy(first, 0, chips, 0, 3);
        System.arraycopy(second, 0, chips, 3, 3);
        type = ui.choice(form, getString(R.string.type), TYPES, medicine.type);
        purpose = ui.field(form, getString(R.string.purpose), Ui.TEXT,
                medicine.purpose);
        tamilNote = ui.field(form, getString(R.string.tamil_note_field), Ui.TEXT, medicine.tamilNote);
        dose =  ui.field(form, getString(R.string.dose_prescribed), Ui.TEXT, medicine.dose);
        frequency = ui.field(form, getString(R.string.frequency_prescribed), Ui.TEXT, medicine.frequency);
        days = ui.field(form, getString(R.string.duration_days), Ui.WHOLE, medicine.days);
        Runnable syncChips = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < chips.length; i++) {
                    ui.setChip(chips[i], FrequencyChips.isSelected(i, Ui.value(frequency),
                            Ui.value(days), labels));
                }
            }
        };
        Ui.onTextChanged(frequency, syncChips);
        Ui.onTextChanged(days, syncChips);
        syncChips.run();
        notes = ui.field(form, getString(R.string.notes), Ui.MULTILINE, medicine.notes);
        bought = ui.checkBox(form, getString(R.string.bought), medicine.bought);
        Runnable updateWarning = new Runnable() {
            @Override
            public void run() {
                String text = ui.avoidWarning(Ui.value(name), avoid);
                warning.setText(text);
                warning.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
            }
        };
        Ui.onTextChanged(name, updateWarning);
        updateWarning.run();
        // One switch instead of a second button: the reminder form opens after saving.
        LinearLayout remindCard = ui.card(content, (View.OnClickListener) null);
        remind = ui.toggle(remindCard, getString(R.string.remind_me), false);
        ui.secondary(remindCard, getString(R.string.remind_me_sub));
        ui.primary(dockBar(), getString(R.string.save_medicine),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        validateAndSave(avoid);
                    }
                });
        if (id != 0) {
            deleteButton = ui.destructive(content, getString(R.string.delete_medicine), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirm(getString(R.string.delete_medicine_q), getString(R.string.delete_medicine_text, medicine.name), getString(R.string.delete), new Runnable() {
                        @Override
                        public void run() {
                            MedicineReminders.dismissForMedicine(
                                    MedicineFormActivity.this, medicine.id);
                            repo.deleteMedicine(medicine.id);
                            Reminders.rescheduleAll(MedicineFormActivity.this);
                            finish();
                        }
                    });
                }
            });
        }
        trackChanges();
    }

    // ---- Fill the form from a prescription (suggest only; the user checks every field) ----

    private void addPrescriptionReader() {
        LinearLayout card = ui.card(content, (View.OnClickListener) null);
        ui.section(card, getString(R.string.rx_fill_title));
        if (OcrEngines.get() != null) {
            ui.secondaryButton(card, getString(R.string.rx_scan), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent pick = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
                    startActivityForResult(pick, PICK_PRESCRIPTION);
                }
            });
        }
        ui.secondaryButton(card, getString(R.string.rx_paste), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPasteDialog();
            }
        });
        readNote = ui.secondary(card, getString(R.string.rx_check));
        readNote.setVisibility(View.GONE);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_PRESCRIPTION && result == RESULT_OK && data != null
                && data.getData() != null) {
            readPhoto(data.getData());
        }
    }

    private void showPasteDialog() {
        final EditText text = new EditText(this);
        text.setMinLines(6);
        text.setGravity(android.view.Gravity.TOP);
        text.setHint(R.string.rx_paste_hint);
        text.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new AlertDialog.Builder(this)
                .setTitle(R.string.rx_paste)
                .setView(text)
                .setPositiveButton(R.string.rx_read, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        handlePrescriptionText(text.getText().toString());
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Reads the photo on a background thread; nothing leaves the phone. */
    private void readPhoto(final Uri uri) {
        final OcrEngine engine = OcrEngines.get();
        if (engine == null) {
            return;
        }
        toast(getString(R.string.rx_reading));
        new Thread(new Runnable() {
            @Override
            public void run() {
                String found = null;
                try {
                    found = engine.read(MedicineFormActivity.this, decode(uri));
                } catch (Throwable failed) {
                    found = null;
                }
                final String text = found;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        if (text == null) {
                            toast(getString(R.string.rx_failed));
                        } else {
                            handlePrescriptionText(text);
                        }
                    }
                });
            }
        }).start();
    }

    /** The photo, turned upright and no larger than the OCR needs. */
    private Bitmap decode(Uri uri) throws java.io.IOException {
        java.io.InputStream in = getContentResolver().openInputStream(uri);
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeStream(in, null, bounds);
        in.close();
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 2600) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        in = getContentResolver().openInputStream(uri);
        Bitmap bitmap = BitmapFactory.decodeStream(in, null, options);
        in.close();
        // The orientation tag is read from a short-lived copy (a file path works on every Android).
        int turn = 0;
        java.io.File copy = new java.io.File(getCacheDir(), "rx_orientation.tmp");
        try {
            in = getContentResolver().openInputStream(uri);
            java.io.FileOutputStream out = new java.io.FileOutputStream(copy);
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            out.close();
            in.close();
            switch (new ExifInterface(copy.getPath()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, 1)) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    turn = 90;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    turn = 180;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    turn = 270;
                    break;
                default:
                    break;
            }
        } finally {
            copy.delete();
        }
        if (bitmap == null || turn == 0) {
            return bitmap;
        }
        Matrix matrix = new Matrix();
        matrix.postRotate(turn);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix,
                true);
    }

    private void handlePrescriptionText(String text) {
        final List<PrescriptionParser.Item> items = PrescriptionParser.parse(text);
        if (items.isEmpty()) {
            toast(getString(R.string.rx_none));
        } else if (items.size() == 1) {
            applyPrescription(items.get(0));
        } else {
            String[] names = new String[items.size()];
            for (int i = 0; i < names.length; i++) {
                names[i] = items.get(i).name;
            }
            new AlertDialog.Builder(this)
                    .setTitle(R.string.rx_choose_title)
                    .setItems(names, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            applyPrescription(items.get(which));
                        }
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        }
    }

    /** Copies only what was read. A field that was not found keeps what the user typed. */
    private void applyPrescription(PrescriptionParser.Item item) {
        name.setText(item.name);
        for (int i = 0; i < TYPES.length; i++) {
            if (TYPES[i].equals(item.type)) {
                type.setSelection(i);
            }
        }
        if (!item.dose.isEmpty()) {
            dose.setText(item.dose);
        }
        PrescriptionFill.Fields fields = PrescriptionFill.fields(item,
                new PrescriptionFill.Words(getString(R.string.chip_once_daily),
                        getString(R.string.chip_twice_daily), getString(R.string.freq_times),
                        getString(R.string.freq_bedtime), getString(R.string.freq_as_needed),
                        getString(R.string.chip_after_food), getString(R.string.food_before),
                        getString(R.string.food_with)));
        if (!fields.frequency.isEmpty()) {
            frequency.setText(fields.frequency);
        }
        if (!fields.days.isEmpty()) {
            days.setText(fields.days);
        }
        readNote.setVisibility(View.VISIBLE);
    }

    /** Quick-fill listener for a group of chips whose first chip has the given overall index. */
    private Ui.Toggled chipListener(final String[] labels, final int offset) {
        return new Ui.Toggled() {
            @Override
            public void toggled(int index, boolean on) {
                FrequencyChips.Fields fields = FrequencyChips.toggle(index + offset, on,
                        Ui.value(frequency), Ui.value(days), labels);
                frequency.setText(fields.frequency);
                days.setText(fields.days);
            }
        };
    }

    private void validateAndSave(List<Avoid> avoid) {
        boolean valid = new FormCheck()
                .field(name, Validator.required(Ui.value(name), R.string.medicine_name))
                .field(days, Validator.optionalWhole(Ui.value(days), R.string.duration, 3650))
                .ok();
        if (!valid) {
            return;
        }
        String warning = ui.avoidWarning(Ui.value(name), avoid);
        if (warning.isEmpty()) {
            save();
        } else {
            confirm(getString(R.string.warn_avoid_title),
                    getString(R.string.warn_record_text, warning),
                    getString(R.string.record_anyway), new Runnable() {
                        @Override
                        public void run() {
                            save();
                        }
                    });
        }
    }

    private void save() {
        // What the reminders made from this medicine copied earlier.
        String oldName = medicine.name;
        String oldDose = medicine.dose;
        medicine.name = Ui.value(name);
        medicine.type = TYPES[type.getSelectedItemPosition()];
        medicine.dose = Ui.value(dose);
        medicine.purpose = Ui.value(purpose);
        medicine.tamilNote = Ui.value(tamilNote);
        medicine.frequency = Ui.value(frequency);
        medicine.days = Ui.value(days);
        medicine.notes = Ui.value(notes);
        medicine.bought = bought.isChecked();
        repo.save(medicine);
        updateReminders(oldName, oldDose);
        boolean setReminder = remind.isChecked();
        finish();
        if (setReminder) {
            // The existing reminder form, filled from this medicine. Nothing is created here.
            startActivity(intent(ReminderFormActivity.class,
                    ReminderFormActivity.MEDICINE_ID, medicine.id));
        }
    }

    /**
     * Reminders made from this medicine show its new name and dose (unless the user changed
     * that value in the reminder itself). Their alarms are planned again, which also cancels
     * the ones that no longer apply, and a notification already showing the old text is removed.
     */
    private void updateReminders(String oldName, String oldDose) {
        List<Reminder> changed = new ArrayList<Reminder>();
        for (Reminder r : repo.reminders()) {
            if (r.medicineId != medicine.id) {
                continue;
            }
            String newName = ReminderSync.follow(r.medicine, oldName, medicine.name);
            String newDose = ReminderSync.follow(r.dose, oldDose, medicine.dose);
            if (!newName.equals(r.medicine) || !newDose.equals(r.dose)) {
                r.medicine = newName;
                r.dose = newDose;
                repo.save(r);
                changed.add(r);
            }
        }
        if (!changed.isEmpty()) {
            Reminders.rescheduleAll(this);
            // A dose that is showing now carries the new text instead of vanishing.
            for (Reminder r : changed) {
                MedicineReminders.refreshShown(this, r);
            }
        }
    }
}
