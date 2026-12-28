package com.tsi.kidsmed.ui;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Photo;
import com.tsi.kidsmed.data.PhotoStore;

import java.io.File;

/** Shows a stored PDF page by page, with zoom. */
public class PdfViewActivity extends BaseActivity {
    private ZoomImageView image;
    private TextView position;
    private Button previous, next;
    private File file;
    private int page, pages;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final Photo photo = repo.photo(extra(ID));
        file = photo == null ? null : PhotoStore.file(this, photo.file);
        if (file == null) {
            finish();
            return;
        }
        titles(getString(R.string.pdf_report), null);
        pages = PhotoStore.pdfPageCount(this, file);
        page = state == null ? 0 : state.getInt("page");

        LinearLayout layout = ui.column();
        int pad = ui.size(R.dimen.space_m);
        layout.setPadding(pad, 0, pad, pad);
        image = new ZoomImageView(this);
        image.setContentDescription(getString(R.string.pdf_zoom));
        layout.addView(image, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        position = ui.secondary(layout, "");
        LinearLayout buttons = new LinearLayout(this);
        previous = pageButton(buttons, getString(R.string.previous), -1);
        next = pageButton(buttons, getString(R.string.next), 1);
        ui.add(layout, buttons, 0);
        ui.destructive(layout, getString(R.string.delete_pdf), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm(getString(R.string.delete_pdf_q), getString(R.string.cannot_undo), getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        repo.deletePhoto(photo.id);
                        finish();
                    }
                });
            }
        });
        replaceBody(layout);
        show();
    }

    private Button pageButton(LinearLayout row, String label, final int step) {
        LinearLayout cell = ui.column();
        Button button = ui.secondaryButton(cell, label, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                page += step;
                show();
            }
        });
        row.addView(cell, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return button;
    }

    private void show() {
        page = Math.max(0, Math.min(page, pages - 1));
        position.setText(pages == 0 ? unreadableMessage()
                : getString(R.string.page_of, page + 1, pages));
        previous.setEnabled(page > 0);
        next.setEnabled(page < pages - 1);
        previous.setAlpha(previous.isEnabled() ? 1f : 0.4f);
        next.setAlpha(next.isEnabled() ? 1f : 0.4f);
        if (pages == 0) {
            return;
        }
        final int wanted = page;
        Tasks.THUMBNAILS.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bitmap = PhotoStore.renderPdf(PdfViewActivity.this, file, wanted, 2048);
                Tasks.MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (wanted != page) {
                            return;
                        }
                        if (bitmap == null) {
                            toast(getString(R.string.page_unreadable));
                        } else {
                            image.show(bitmap);
                        }
                    }
                });
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("page", page);
    }
}
