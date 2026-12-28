package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.PhotoStore;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Entry;

/** Draws one timeline, report or search entry: type colour, text and thumbnail. */
final class EntryRows {
    private EntryRows() { }

    static void add(final BaseActivity screen, LinearLayout parent, final Entry entry) {
        int color;
        int icon;
        String kind;
        switch (entry.kind) {
            case RECORD:
                color = R.color.type_record;
                icon = R.drawable.ic_reports;
                kind = Texts.value(screen, entry.docType);
                break;
            case VISIT:
                color = R.color.type_visit;
                icon = R.drawable.ic_hospital;
                kind = screen.getString(R.string.kind_visit);
                break;
            case MEDICINE:
                color = R.color.type_visit;
                icon = R.drawable.ic_medicine;
                kind = screen.getString(R.string.kind_medicine);
                break;
            case VACCINE:
                color = R.color.type_vaccine;
                icon = R.drawable.ic_vaccine;
                kind = screen.getString(R.string.value_vaccination_type);
                break;
            default:
                color = R.color.type_purchase;
                icon = R.drawable.ic_medicine;
                kind = screen.getString(R.string.kind_purchase);
                break;
        }
        String count = entry.attachments > 1
                ? " - " + Texts.plural(screen, R.plurals.files_count, entry.attachments) : "";
        ImageView picture = screen.ui.row(parent, color, icon, entry.title,
                kind + " - " + Dates.display(entry.date) + "\n" + entry.subtitle + count,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        screen.open(entry);
                    }
                });
        if (!entry.file.isEmpty()) {
            picture.clearColorFilter();
            picture.setPadding(0, 0, 0, 0);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setBackgroundResource(R.drawable.bg_photo);
            picture.setClipToOutline(true);
            Thumbs.load(picture, PhotoStore.file(screen, entry.file),
                    screen.ui.size(R.dimen.list_thumb));
        }
    }
}
