package com.tsi.kidsmed.ui;

import android.content.Context;
import android.graphics.Bitmap;

/**
 * Reads the text in a photo, on the phone. The sideload build has no engine; the Android Studio
 * build adds {@code TesseractOcr}, which {@link OcrEngines} finds by name.
 */
public interface OcrEngine {
    /** Blocks until done, so call it off the main thread. Returns the text, maybe empty. */
    String read(Context context, Bitmap photo) throws Exception;
}
