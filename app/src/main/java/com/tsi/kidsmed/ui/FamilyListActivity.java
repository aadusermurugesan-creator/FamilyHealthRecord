package com.tsi.kidsmed.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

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
                    : (age.isEmpty() ? child.relationship : child.relationship + " \u00b7 " + age);
            ui.memberRow(content, child.name, detail,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            startActivity(intent(ChildActivity.class, CHILD_ID, child.id));
                        }
                    }, getString(R.string.delete_person_desc, child.name),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            MemberDeletion.confirmAndDelete(FamilyListActivity.this, child,
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            refresh();
                                        }
                                    });
                        }
                    });
        }
    }
}
