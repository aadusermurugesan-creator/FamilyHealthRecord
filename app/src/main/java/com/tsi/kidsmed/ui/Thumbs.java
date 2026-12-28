package com.tsi.kidsmed.ui;

import android.graphics.Bitmap;
import android.util.LruCache;
import android.widget.ImageView;

import com.tsi.kidsmed.data.PhotoStore;

import java.io.File;

/** Loads thumbnails of photos and PDF first pages in the background, with a small cache. */
final class Thumbs {
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8 / 1024)) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount() / 1024;
                }
            };

    private Thumbs() { }

    static void load(final ImageView view, final File file, final int size) {
        if (file == null) {
            return;
        }
        final String key = file.getName() + ':' + size;
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        Tasks.THUMBNAILS.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bitmap = PhotoStore.decode(view.getContext(), file, size * 2);
                Tasks.MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (bitmap != null) {
                            CACHE.put(key, bitmap);
                            view.setImageBitmap(bitmap);
                        }
                    }
                });
            }
        });
    }
}
