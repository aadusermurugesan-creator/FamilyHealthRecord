package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Contact;

import java.util.ArrayList;
import java.util.List;

/** Emergency contacts and other current medicines of one member. */
public class EmergencyEditActivity extends BaseActivity {
    private static final int SLOTS = 3;

    private final EditText[] names = new EditText[SLOTS];
    private final EditText[] phones = new EditText[SLOTS];
    private EditText medicines;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final Child child = repo.child(extra(CHILD_ID));
        if (child == null) {
            finish();
            return;
        }
        titles(getString(R.string.emergency_contacts), child.name);
        List<Contact> contacts = repo.contacts(child.id);
        for (int i = 0; i < SLOTS; i++) {
            Contact contact = i < contacts.size() ? contacts.get(i) : new Contact();
            LinearLayout card = ui.card(content, (View.OnClickListener) null);
            names[i] = ui.field(card, getString(R.string.contact_n, i + 1), Ui.NAME,
                    contact.name);
            phones[i] = ui.field(card, getString(R.string.phone_number), InputType.TYPE_CLASS_PHONE,
                    contact.phone);
        }
        LinearLayout card = ui.card(content, (View.OnClickListener) null);
        medicines = ui.field(card, getString(R.string.other_current), Ui.MULTILINE,
                child.currentMedicines);
        ui.secondary(card, getString(R.string.reminder_listed));
        ui.primary(dockBar(), getString(R.string.save), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save(child);
            }
        });
        trackChanges();
    }

    private void save(Child child) {
        FormCheck check = new FormCheck();
        List<Contact> contacts = new ArrayList<Contact>();
        for (int i = 0; i < SLOTS; i++) {
            String name = Ui.value(names[i]);
            String phone = Ui.value(phones[i]);
            if (name.isEmpty() && phone.isEmpty()) {
                check.field(names[i], (String) null).field(phones[i], (String) null);
                continue;
            }
            check.field(names[i], name.isEmpty() ? getString(R.string.enter_contact_name) : null)
                    .field(phones[i], phone.matches("[0-9+*#() .-]{3,30}") ? null
                            : getString(R.string.enter_phone));
            Contact contact = new Contact();
            contact.name = name;
            contact.phone = phone;
            contacts.add(contact);
        }
        if (!check.ok()) {
            return;
        }
        child.currentMedicines = Ui.value(medicines);
        repo.save(child);
        repo.replaceContacts(child.id, contacts);
        finish();
    }
}
