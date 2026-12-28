package com.tsi.kidsmed.ui;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Photo;
import com.tsi.kidsmed.data.PhotoStore;

import java.io.File;

/** Full-screen photo with zoom and delete. */
public class PhotoViewActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final Photo photo = repo.photo(extra(ID));
        final File file = photo == null ? null : PhotoStore.file(this, photo.file);
        if (file == null) {
            finish();
            return;
        }
        LinearLayout layout = ui.column();
        layout.setBackgroundResource(R.color.photo_background);
        int pad = ui.size(R.dimen.space_l);
        layout.setPadding(pad, 0, pad, pad);
        titles(getString(R.string.photo), null);
        final ZoomImageView image = new ZoomImageView(this);
        image.setContentDescription(getString(R.string.photo_zoom));
        layout.addView(image, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        ui.destructive(layout, getString(R.string.delete_photo), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm(getString(R.string.delete_photo_q), getString(R.string.cannot_undo), getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        repo.deletePhoto(photo.id);
                        finish();
                    }
                });
            }
        });
        replaceBody(layout);
        Tasks.THUMBNAILS.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bitmap = PhotoStore.decode(PhotoViewActivity.this, file, 2048);
                Tasks.MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (bitmap == null) {
                            toast(unreadableMessage());
                        } else {
                            image.show(bitmap);
                        }
                    }
                });
            }
        });
    }
}
