package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.content.Intent;
import android.view.View;
import android.widget.Switch;
import java.util.List;
import com.tsi.kidsmed.logic.HeaderText;
import android.widget.CompoundButton;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.security.AppLock;

/** One member's emergency card, with editing, sharing and the lock screen setting. */
public class EmergencyActivity extends BaseActivity {
    @Override
    void refresh() {
        final Child child = repo.child(extra(CHILD_ID));
        if (child == null) {
            finish();
            return;
        }
        titles(getString(R.string.emergency_card), HeaderText.emergencyLine(new AppWords(this)));
        clearHeaderActions();
        content.removeAllViews();
        ui.inputs.clear();
        // Member chips: no "All" and no add button on this screen.
        final List<Child> children = repo.children();
        if (children.size() > 1) {
            String[] labels = new String[children.size()];
            int selected = 0;
            for (int i = 0; i < labels.length; i++) {
                labels[i] = children.get(i).name;
                if (children.get(i).id == child.id) {
                    selected = i;
                }
            }
            ui.memberChips(content, labels, selected, new Ui.Selection() {
                @Override
                public void selected(int index) {
                    if (index >= 0 && children.get(index).id != child.id) {
                        getIntent().putExtra(CHILD_ID, children.get(index).id);
                        refresh();
                    }
                }
            }, null, null, null);
        }
        final EmergencyCardView card = new EmergencyCardView(repo, child);
        card.render(this, ui, content);
        // A large red button for the first contact, as on the emergency card design.
        final java.util.List<com.tsi.kidsmed.data.Models.Contact> contacts =
                repo.contacts(child.id);
        if (!contacts.isEmpty()) {
            ui.destructive(content, getString(R.string.call_contact_button),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            EmergencyCardView.dial(EmergencyActivity.this, contacts.get(0).phone);
                        }
                    });
        }
        // The lock-screen setting: a switch card with the warning that anyone can read it.
        LinearLayout setting = ui.card(content, (View.OnClickListener) null);
        if (!AppLock.isEnabled(this)) {
            ui.secondary(setting, getString(R.string.lock_off_card));
        } else {
            Switch show = ui.toggle(setting, getString(R.string.lock_screen_title),
                    AppLock.emergencyChild(this) == child.id);
            show.setId(View.NO_ID);
            show.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton button, boolean checked) {
                    AppLock.setEmergencyChild(EmergencyActivity.this, checked ? child.id : 0);
                }
            });
            ui.secondary(setting, getString(R.string.lock_screen_warn));
        }
        ui.secondaryButton(content, getString(R.string.edit_card), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(EmergencyEditActivity.class, CHILD_ID, child.id));
            }
        });
        ui.textButton(content, getString(R.string.share_card), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                share(card);
            }
        });
        ui.textButton(content, getString(R.string.edit_blood),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(intent(ChildFormActivity.class, CHILD_ID, child.id));
                    }
                });
    }

    private void share(final EmergencyCardView card) {
        confirm(getString(R.string.health_data_title), getString(R.string.card_health_data), getString(R.string.share), new Runnable() {
            @Override
            public void run() {
                Intent send = new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, card.text(EmergencyActivity.this));
                startActivity(Intent.createChooser(send, getString(R.string.share_card_title)));
            }
        });
    }
}
