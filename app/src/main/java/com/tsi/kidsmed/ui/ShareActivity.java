package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.R;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Record;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.data.ShareProvider;
import com.tsi.kidsmed.data.SummaryPdf;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.security.AppLock;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;

/** Pick records, create a PDF on the phone and hand it to the Android share sheet. */
public class ShareActivity extends BaseActivity {
    /** A PDF that is ready and not yet shown in the share sheet. */
    private static File ready;

    private long childId;
    private HashSet<String> chosen = new HashSet<String>();
    private boolean photos = true;

    @Override
    @SuppressWarnings("unchecked")
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.share_doctor), getString(R.string.share_choose));
        if (state == null) {
            ready = null;
            childId = extra(CHILD_ID);
            if (childId == 0 && repo.children().size() == 1) {
                childId = repo.children().get(0).id;
            }
            selectDefaults();
        } else {
            childId = state.getLong("child");
            photos = state.getBoolean("photos");
            chosen = new HashSet<String>((ArrayList<String>) state.getStringArrayList("chosen")
                    .clone());
        }
        // The action stays docked at the bottom while the list scrolls.
        ui.primary(dockBar(), getString(R.string.create_share), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Child current = repo.child(childId);
                if (current == null) {
                    toast(getString(R.string.choose_member));
                } else {
                    create(current);
                }
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong("child", childId);
        state.putBoolean("photos", photos);
        state.putStringArrayList("chosen", new ArrayList<String>(chosen));
    }

    @Override
    void refresh() {
        sendWhenReady();
        content.removeAllViews();
        ui.inputs.clear();
        final Child child = repo.child(childId);
        ui.body(content, getString(R.string.share_intro));
        ui.secondaryButton(content, child == null ? getString(R.string.choose_member)
                : getString(R.string.member_line, child.name),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseChild(getString(R.string.share_records_of), new ChildChoice() {
                            @Override
                            public void chosen(long id) {
                                if (id != childId) {
                                    childId = id;
                                    chosen.clear();
                                    childId = id;
                                    selectDefaults();
                                }
                                refresh();
                            }
                        });
                    }
                });
        if (child == null) {
            return;
        }
        ui.section(content, getString(R.string.records_to_include));
        LinearLayout card = ui.card(content, (View.OnClickListener) null);
        option(card, SummaryPdf.PROFILE, getString(R.string.include_health));
        if (child.hasInsurance()) {
            option(card, SummaryPdf.INSURANCE, getString(R.string.include_insurance));
        }
        for (Visit v : repo.visits(childId)) {
            option(card, "visit:" + v.id, getString(R.string.visit_option, Dates.display(v.date), v.hospital));
        }
        for (Record r : repo.records(childId)) {
            option(card, "record:" + r.id,
                    Texts.value(this, r.type) + " " + Dates.display(r.date) + " - "
                    + Texts.recordTitle(this, r.title, r.type));
        }
        for (Vaccination x : repo.vaccinations(childId)) {
            option(card, "vaccination:" + x.id,
                    getString(R.string.vaccination_option, x.name, x.doseNumber));
        }
        CheckBox include = ui.checkBox(card, getString(R.string.include_photos), photos);
        include.setId(View.NO_ID);
        include.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                photos = checked;
            }
        });
    }

    /** The profile is ticked at first, and the insurance details too when some are recorded. */
    private void selectDefaults() {
        chosen.add(SummaryPdf.PROFILE);
        Child current = repo.child(childId);
        if (current != null && current.hasInsurance()) {
            chosen.add(SummaryPdf.INSURANCE);
        }
    }

    private void option(LinearLayout parent, final String key, String label) {
        CheckBox box = ui.checkBox(parent, label, chosen.contains(key));
        // The selection is kept in "chosen", not in view state.
        box.setId(View.NO_ID);
        box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (checked) {
                    chosen.add(key);
                } else {
                    chosen.remove(key);
                }
            }
        });
    }

    private void create(final Child child) {
        if (chosen.isEmpty()) {
            toast(getString(R.string.choose_one_record));
            return;
        }
        final HashSet<String> keys = new HashSet<String>(chosen);
        final boolean include = photos;
        confirm(getString(R.string.health_data_title),
                getString(R.string.health_data_pdf, child.name), getString(R.string.create_and_share),
                new Runnable() {
                    @Override
                    public void run() {
                        Tasks.runBlocking(ShareActivity.this, getString(R.string.creating_pdf), new Tasks.Job() {
                            @Override
                            public void run(Context context) throws Exception {
                                ready = SummaryPdf.create(context, child.id, keys, include);
                            }
                        }, null, getString(R.string.pdf_failed), false);
                        showProgress();
                    }
                });
    }

    private void sendWhenReady() {
        File file = ready;
        if (file == null || !file.isFile()) {
            return;
        }
        ready = null;
        Uri uri = ShareProvider.uriFor(file);
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("application/pdf")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri(getString(R.string.share_subject), uri));
        startActivity(Intent.createChooser(send, getString(R.string.share_pdf))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }
}
