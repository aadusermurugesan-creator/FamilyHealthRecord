package com.tsi.kidsmed.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

/** Image with pinch zoom, drag, and double-tap to zoom in or reset. */
final class ZoomImageView extends ImageView {
    private static final float MAX_ZOOM = 6f;

    private final Matrix matrix = new Matrix();
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;
    private Bitmap bitmap;
    /** Zoom relative to "fit to screen". */
    private float zoom = 1f;

    ZoomImageView(Context context) {
        super(context);
        setScaleType(ScaleType.MATRIX);
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        zoomBy(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                        return true;
                    }
                });
        gestureDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                        matrix.postTranslate(-dx, -dy);
                        apply();
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        if (zoom > 1.01f) {
                            fit();
                        } else {
                            zoomBy(3f, e.getX(), e.getY());
                        }
                        return true;
                    }
                });
    }

    void show(Bitmap image) {
        bitmap = image;
        setImageBitmap(image);
        fit();
    }

    private void fit() {
        if (bitmap == null || getWidth() == 0) {
            return;
        }
        zoom = 1f;
        float scale = Math.min((float) getWidth() / bitmap.getWidth(),
                (float) getHeight() / bitmap.getHeight());
        matrix.setScale(scale, scale);
        apply();
    }

    private void zoomBy(float factor, float x, float y) {
        float target = Math.max(1f, Math.min(MAX_ZOOM, zoom * factor));
        matrix.postScale(target / zoom, target / zoom, x, y);
        zoom = target;
        apply();
    }

    /** Keeps the image centred when small and edge-aligned when large. */
    private void apply() {
        if (bitmap == null) {
            return;
        }
        float[] m = new float[9];
        matrix.getValues(m);
        float width = bitmap.getWidth() * m[Matrix.MSCALE_X];
        float height = bitmap.getHeight() * m[Matrix.MSCALE_Y];
        matrix.postTranslate(correction(m[Matrix.MTRANS_X], width, getWidth()),
                correction(m[Matrix.MTRANS_Y], height, getHeight()));
        setImageMatrix(matrix);
        invalidate();
    }

    private static float correction(float offset, float size, float view) {
        if (size <= view) {
            return (view - size) / 2 - offset;
        }
        if (offset > 0) {
            return -offset;
        }
        return Math.max(0, view - size - offset);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        fit();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        return true;
    }
}
