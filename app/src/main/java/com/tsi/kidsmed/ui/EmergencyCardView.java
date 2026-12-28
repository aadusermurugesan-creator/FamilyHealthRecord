package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.content.Context;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.util.TypedValue;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Contact;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.logic.ProfileText;

import java.util.ArrayList;
import java.util.List;

/** The content of one emergency card, on screen and as shareable text. */
final class EmergencyCardView {
    final Child child;
    private final List<Avoid> avoid;
    private final List<Contact> contacts;
    /** Doctor of the latest visit that names one; empty when none is recorded. */
    private String doctor = "";
    private final List<String> medicines = new ArrayList<String>();

    EmergencyCardView(Repo repo, Child child) {
        this.child = child;
        avoid = repo.avoidList(child.id);
        contacts = repo.contacts(child.id);
        String today = Dates.today();
        for (com.tsi.kidsmed.data.Models.Visit v : repo.visits(child.id)) {
            if (!v.doctor.isEmpty()) {
                doctor = v.doctor;
                break;
            }
        }
        for (Reminder r : repo.reminders()) {
            if (r.childId == child.id && MedicinePlanner.isActive(r.start, r.end, today)) {
                medicines.add(r.medicine + (r.dose.isEmpty() ? "" : ", " + r.dose));
            }
        }
        if (!child.currentMedicines.isEmpty()) {
            medicines.add(child.currentMedicines);
        }
    }

    private String heading(Context context) {
        String age = Texts.age(context, child.dob, Dates.today());
        return age.isEmpty() ? child.name : context.getString(R.string.heading_age, child.name, age);
    }

    private String blood(Context context) {
        return child.bloodGroup.isEmpty() ? context.getString(R.string.not_recorded)
                : Texts.value(context, child.bloodGroup);
    }

    private String weight(Context context) {
        return child.weight.isEmpty() ? context.getString(R.string.not_recorded) : context.getString(R.string.kg_value, child.weight);
    }

    private String allergies(Context context) {
        return child.allergies.isEmpty() ? context.getString(R.string.none_recorded) : child.allergies;
    }

    void render(final Activity activity, Ui ui, LinearLayout content) {
        Context context = activity;
        // Identity: a large blood group box, the name with age, and the weight.
        LinearLayout person = ui.card(content, (View.OnClickListener) null);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView box = new TextView(context, null, 0, R.style.Text_Strong);
        box.setText(child.bloodGroup.isEmpty() ? "?" : Texts.value(context, child.bloodGroup));
        box.setGravity(Gravity.CENTER);
        box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        box.setTextColor(context.getResources().getColor(R.color.header_start));
        box.setBackgroundResource(R.drawable.bg_hero);
        box.setMinWidth(ui.size(R.dimen.touch) + ui.size(R.dimen.space_l));
        box.setMinHeight(ui.size(R.dimen.touch) + ui.size(R.dimen.space_l));
        box.setContentDescription(context.getString(R.string.colon_line,
                context.getString(R.string.blood_group), blood(context)));
        row.addView(box, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout names = ui.column();
        names.setPadding(ui.size(R.dimen.space_m), 0, 0, 0);
        ui.title(names, heading(context));
        ui.secondary(names, context.getString(R.string.colon_line,
                context.getString(R.string.weight), weight(context)));
        row.addView(names, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        person.addView(row);
        // Allergies and medicines to avoid keep the error colours; hidden rows when empty.
        LinearLayout alert = ui.card(content, R.drawable.bg_banner_danger);
        ui.overline(alert, context.getString(R.string.cap_allergies), R.color.danger_label);
        ui.strong(alert, allergies(context))
                .setTextColor(activity.getResources().getColor(R.color.danger));
        if (!avoid.isEmpty()) {
            ui.overline(alert, context.getString(R.string.cap_avoid), R.color.danger_label);
        }
        for (Avoid entry : avoid) {
            ui.strong(alert, Ui.describe(entry))
                    .setTextColor(activity.getResources().getColor(R.color.danger));
        }
        if (!medicines.isEmpty()) {
            LinearLayout current = ui.card(content, (View.OnClickListener) null);
            ui.overline(current, context.getString(R.string.current_medicines),
                    R.color.text_secondary);
            for (String medicine : medicines) {
                ui.body(current, medicine);
            }
        }
        if (!doctor.isEmpty()) {
            LinearLayout doc = ui.card(content, (View.OnClickListener) null);
            ui.overline(doc, context.getString(R.string.cap_doctor), R.color.text_secondary);
            ui.strong(doc, doctor);
        }
        LinearLayout people = ui.card(content, (View.OnClickListener) null);
        ui.overline(people, context.getString(R.string.cap_contact), R.color.text_secondary);
        if (contacts.isEmpty()) {
            ui.secondary(people, context.getString(R.string.none_recorded));
        }
        for (final Contact contact : contacts) {
            LinearLayout line = new LinearLayout(context);
            line.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout text = ui.column();
            ui.strong(text, contact.name);
            ui.secondary(text, contact.phone);
            line.addView(text, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            // Round call button: opens the dialler (ACTION_DIAL), so no phone permission is used.
            ImageButton call = new ImageButton(context);
            call.setImageResource(R.drawable.ic_call);
            call.setColorFilter(0xFFFFFFFF);
            call.setBackgroundResource(R.drawable.bg_call_button);
            call.setContentDescription(context.getString(R.string.call_name, contact.name));
            call.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dial(activity, contact.phone);
                }
            });
            line.addView(call, new LinearLayout.LayoutParams(
                    ui.size(R.dimen.header_button), ui.size(R.dimen.header_button)));
            ui.add(people, line, R.dimen.space_s, LinearLayout.LayoutParams.MATCH_PARENT);
        }
    }

    /** Opens the dialler with the number; the user places the call, so no permission is needed. */
    static void dial(Activity activity, String phone) {
        String number = com.tsi.kidsmed.logic.PhoneNumber.dialable(phone);
        if (number.isEmpty()) {
            Toast.makeText(activity, activity.getString(R.string.bad_phone_number), Toast.LENGTH_LONG).show();
            return;
        }
        try {
            activity.startActivity(
                    new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, activity.getString(R.string.no_phone_app), Toast.LENGTH_LONG).show();
        }
    }

    String text(Context context) {
        StringBuilder text = new StringBuilder(context.getString(R.string.emergency_card)).append('\n')
                .append(heading(context)).append('\n')
                .append(context.getString(R.string.colon_line, context.getString(R.string.blood_group), blood(context))).append('\n')
                .append(context.getString(R.string.colon_line, context.getString(R.string.weight), weight(context))).append('\n')
                .append(context.getString(R.string.allergies_line, allergies(context)));
        for (Avoid entry : avoid) {
            text.append('\n').append(context.getString(R.string.avoid_line, Ui.describe(entry)));
        }
        text.append('\n').append(context.getString(R.string.colon_line, context.getString(R.string.current_medicines),
                medicines.isEmpty() ? context.getString(R.string.none_recorded) : ""));
        for (String medicine : medicines) {
            text.append("\n- ").append(medicine);
        }
        text.append('\n').append(context.getString(R.string.colon_line, context.getString(R.string.emergency_contacts),
                contacts.isEmpty() ? context.getString(R.string.none_recorded) : ""));
        for (Contact contact : contacts) {
            text.append("\n- ").append(contact.name).append(": ").append(contact.phone);
        }
        return text.toString();
    }
}
