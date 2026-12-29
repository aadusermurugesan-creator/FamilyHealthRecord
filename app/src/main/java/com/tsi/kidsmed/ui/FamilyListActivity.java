package com.tsi.kidsmed.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.logic.Dates;

/** All family members: open, edit or delete each one, and add a new one. */
public class FamilyListActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.family_members), getString(R.string.family_members_detail));
        ui.primary(dockBar(), getString(R.string.add_member), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(FamilyListActivity.this, ChildFormActivity.class));
            }
        });
    }

    @Override
    void refresh() {
        content.removeAllViews();
        List<Child> children = repo.children();
        if (children.isEmpty()) {
            ui.emptyState(content, R.drawable.ic_person, getString(R.string.no_members_title),
                    getString(R.string.no_members_text));
            return;
        }
        String today = Dates.today();
        for (final Child child : children) {
            String age = Texts.age(this, child.dob, today);
            String detail = child.relationship.isEmpty() ? age
                    : (age.isEmpty() ? Texts.value(this, child.relationship)
                    : Texts.value(this, child.relationship) + " \u00b7 " + age);
            List<String> texts = new ArrayList<String>();
            List<Ui.Tone> tones = new ArrayList<Ui.Tone>();
            if (!child.bloodGroup.isEmpty() && !"Unknown".equals(child.bloodGroup)) {
                texts.add(getString(R.string.blood_group) + " " + child.bloodGroup);
                tones.add(Ui.Tone.INFO);
            }
            if (!child.allergies.isEmpty()) {
                texts.add(getString(R.string.pill_allergy));
                tones.add(Ui.Tone.DANGER);
            }
            if (child.hasInsurance()) {
                texts.add(getString(R.string.pill_insured));
                tones.add(Ui.Tone.SUCCESS);
            }
            ui.memberCard(content, child.name, detail,
                    texts.toArray(new String[texts.size()]),
                    tones.toArray(new Ui.Tone[tones.size()]),
                    open(child), getString(R.string.member_options, child.name),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            options(child);
                        }
                    });
        }
    }

    private View.OnClickListener open(final Child child) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(ChildActivity.class, CHILD_ID, child.id));
            }
        };
    }

    /** Open, edit or delete one member. Delete asks for confirmation first. */
    private void options(final Child child) {
        BottomSheet.show(this, ui, child.name,
                new BottomSheet.Item(R.drawable.ic_person, getString(R.string.open_profile),
                        false, new Runnable() {
                            @Override
                            public void run() {
                                startActivity(intent(ChildActivity.class, CHILD_ID, child.id));
                            }
                        }),
                new BottomSheet.Item(R.drawable.ic_edit, getString(R.string.edit), false,
                        new Runnable() {
                            @Override
                            public void run() {
                                startActivity(intent(ChildFormActivity.class, CHILD_ID, child.id)
                                        .putExtra(ID, child.id));
                            }
                        }),
                new BottomSheet.Item(R.drawable.ic_delete, getString(R.string.delete), true,
                        new Runnable() {
                            @Override
                            public void run() {
                                MemberDeletion.confirmAndDelete(FamilyListActivity.this, child,
                                        new Runnable() {
                                            @Override
                                            public void run() {
                                                refresh();
                                            }
                                        });
                            }
                        }));
    }
}
