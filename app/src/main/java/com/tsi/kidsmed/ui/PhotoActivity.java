package com.tsi.kidsmed.ui;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.tsi.kidsmed.logic.Dates;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.CameraProvider;
import com.tsi.kidsmed.data.Models.Photo;
import com.tsi.kidsmed.data.PhotoStore;
import com.tsi.kidsmed.data.Repo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Screen that can attach photos from the camera or gallery. No camera permission is needed: the
 * system camera app takes the picture. The pending request survives screen recreation.
 */
public abstract class PhotoActivity extends BaseActivity {
    private static final int REQUEST_CAMERA = 10;
    private static final int REQUEST_GALLERY = 11;
    private static final int REQUEST_PDF = 12;

    private String ownerType;
    private long ownerId;
    private String cameraFile;

    /** Supplies the record that new photos belong to, saving it first if necessary. */
    interface Owner {
        /** Returns 0 if the record cannot be saved yet. */
        long id();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            ownerType = state.getString("owner_type");
            ownerId = state.getLong("owner_id");
            cameraFile = state.getString("camera_file");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("owner_type", ownerType);
        state.putLong("owner_id", ownerId);
        state.putString("camera_file", cameraFile);
    }

    /** Thumbnails of an owner's photos. */
    void thumbnails(LinearLayout parent, String type, long id) {
        thumbnails(parent, type, id, "", null);
    }

    /**
     * A horizontally scrolling strip of thumbnails. Each shows its date tag below and opens the
     * full-screen viewer (pinch to zoom). With an owner, the strip ends with an "Add photo" tile.
     */
    void thumbnails(LinearLayout parent, final String type, long id, String dateIso,
            final Owner addTo) {
        List<Photo> photos = id == 0 ? new ArrayList<Photo>() : repo.photos(type, id);
        if (photos.isEmpty() && addTo == null) {
            ui.secondary(parent, getString(R.string.no_photos));
            return;
        }
        LinearLayout row = new LinearLayout(this);
        int size = ui.size(R.dimen.thumb);
        String tag = dateIso.isEmpty() ? "" : Dates.display(dateIso);
        for (final Photo photo : photos) {
            LinearLayout item = ui.column();
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundResource(R.drawable.bg_photo);
            image.setClipToOutline(true);
            image.setForeground(getResources().getDrawable(R.drawable.fg_ripple));
            image.setContentDescription(getString(R.string.open_photo_n, row.getChildCount() + 1));
            image.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openAttachment(photo);
                }
            });
            item.addView(image, new LinearLayout.LayoutParams(size, size));
            if (!tag.isEmpty()) {
                TextView date = new TextView(this, null, 0, R.style.Text_Label);
                date.setText(tag);
                date.setMaxWidth(size);
                item.addView(date);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.rightMargin = ui.size(R.dimen.space_s);
            row.addView(item, params);
            Thumbs.load(image, PhotoStore.file(this, photo.file), size);
        }
        if (addTo != null) {
            LinearLayout tile = ui.column();
            tile.setBackgroundResource(R.drawable.bg_card_outlined);
            tile.setGravity(android.view.Gravity.CENTER);
            tile.setFocusable(true);
            ImageView plus = new ImageView(this);
            plus.setImageResource(R.drawable.ic_add);
            plus.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tile.addView(plus, new LinearLayout.LayoutParams(
                    ui.size(R.dimen.icon), ui.size(R.dimen.icon)));
            TextView label = new TextView(this, null, 0, R.style.Text_Label);
            label.setText(getString(R.string.add_photo));
            label.setGravity(android.view.Gravity.CENTER);
            tile.addView(label);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    addPhotoSheet(type, addTo);
                }
            });
            row.addView(tile, new LinearLayout.LayoutParams(size, size));
        }
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        ui.add(parent, scroll, R.dimen.space_s);
    }

    /** Bottom sheet that offers the camera or the gallery. */
    private void addPhotoSheet(final String type, final Owner owner) {
        BottomSheet.show(this, ui, getString(R.string.add_photo),
                new BottomSheet.Item(R.drawable.ic_camera, getString(R.string.take_photo), false,
                        new Runnable() {
                            @Override
                            public void run() {
                                takePhoto(type, owner);
                            }
                        }),
                new BottomSheet.Item(R.drawable.ic_gallery, getString(R.string.choose_gallery),
                        false, new Runnable() {
                            @Override
                            public void run() {
                                pickImages(type, owner);
                            }
                        }));
    }

    void openAttachment(Photo photo) {
        startActivity(intent(PhotoStore.isPdf(photo.file)
                ? PdfViewActivity.class : PhotoViewActivity.class, ID, photo.id));
    }

    void photoButtons(LinearLayout parent, final String type, final Owner owner) {
        ui.outlinedActions(parent,
                new Ui.Tile(R.drawable.ic_camera, getString(R.string.take_photo), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        takePhoto(type, owner);
                    }
                }),
                new Ui.Tile(R.drawable.ic_gallery, getString(R.string.choose_gallery),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                pickImages(type, owner);
                            }
                        }));
    }

    private boolean begin(String type, long id) {
        ownerType = type;
        ownerId = id;
        return id != 0;
    }

    void takePhoto(String type, Owner owner) {
        if (begin(type, owner.id())) {
            openCamera();
        }
    }

    void pickImages(String type, Owner owner) {
        if (begin(type, owner.id())) {
            openGallery();
        }
    }

    void pickPdf(String type, Owner owner) {
        if (begin(type, owner.id())) {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT)
                    .setType("application/pdf")
                    .addCategory(Intent.CATEGORY_OPENABLE);
            if (!openOutside(intent, REQUEST_PDF)) {
                toast(getString(R.string.no_file_app));
            }
        }
    }

    private void openCamera() {
        File file = new File(PhotoStore.cameraDirectory(this), UUID.randomUUID() + ".jpg");
        cameraFile = file.getName();
        Uri uri = CameraProvider.uriFor(file);
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                .putExtra(MediaStore.EXTRA_OUTPUT, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri("photo", uri));
        if (!openOutside(intent, REQUEST_CAMERA)) {
            toast(getString(R.string.no_camera_app));
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT)
                .setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        if (!openOutside(intent, REQUEST_GALLERY)) {
            toast(getString(R.string.no_gallery_app));
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQUEST_CAMERA && cameraFile != null) {
            File file = new File(PhotoStore.cameraDirectory(this), cameraFile);
            cameraFile = null;
            if (result == RESULT_OK && file.length() > 0) {
                store(file, null);
            } else {
                file.delete();
                if (result == RESULT_OK) {
                    toast(getString(R.string.camera_not_saved));
                }
            }
        } else if (request == REQUEST_PDF && result == RESULT_OK && data != null
                && data.getData() != null) {
            storePdf(data.getData());
        } else if (request == REQUEST_GALLERY && result == RESULT_OK && data != null) {
            ClipData clip = data.getClipData();
            List<Uri> picked = new ArrayList<Uri>();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    picked.add(clip.getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                picked.add(data.getData());
            }
            if (!picked.isEmpty()) {
                store(null, picked);
            }
        }
    }

    private void storePdf(final Uri uri) {
        final String type = ownerType;
        final long id = ownerId;
        Tasks.runBlocking(this, getString(R.string.adding_pdf), new Tasks.Job() {
            @Override
            public void run(Context context) throws Exception {
                new Repo(context).addPhoto(type, id, PhotoStore.importPdf(context, uri));
            }
        }, null, getString(R.string.add_pdf_failed), false);
    }

    /**
     * Imports on a background thread, from either a camera file or gallery addresses. The screen
     * is blocked meanwhile: leaving it would withdraw the permission to read the gallery images.
     */
    private void store(final File camera, final List<Uri> gallery) {
        final String type = ownerType;
        final long id = ownerId;
        Tasks.runBlocking(this, getString(R.string.adding_photos), new Tasks.Job() {
            @Override
            public void run(Context context) throws Exception {
                Repo repo = new Repo(context);
                if (camera != null) {
                    try {
                        repo.addPhoto(type, id, PhotoStore.importFile(context, camera));
                    } finally {
                        camera.delete();
                    }
                    return;
                }
                Exception failure = null;
                for (Uri uri : gallery) {
                    // One unreadable image must not stop the others.
                    try {
                        repo.addPhoto(type, id, PhotoStore.importUri(context, uri));
                    } catch (Exception e) {
                        failure = e;
                    }
                }
                if (failure != null) {
                    throw failure;
                }
            }
        }, null, getString(R.string.add_photo_failed), false);
    }
}
