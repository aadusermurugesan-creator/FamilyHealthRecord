package com.tsi.kidsmed.ui;

import android.content.Context;
import android.graphics.Bitmap;

import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Offline text reading with Tesseract (library: Tesseract4Android). The English language file
 * ships in assets/tessdata and is copied once into the app's private storage. Nothing is sent
 * anywhere. Found by name from {@link OcrEngines}; the sideload build does not contain it.
 *
 * NOT BUILD-TESTED: written against the Tesseract4Android 4.x API. Check this file first if the
 * Gradle build fails after the library version changes.
 */
public final class TesseractOcr implements OcrEngine {

    @Override
    public String read(Context context, Bitmap photo) throws Exception {
        if (photo == null) {
            throw new IllegalArgumentException("no photo");
        }
        File root = new File(context.getFilesDir(), "tesseract");
        File tessdata = new File(root, "tessdata");
        File language = new File(tessdata, "eng.traineddata");
        if (!language.exists()) {
            tessdata.mkdirs();
            InputStream in = context.getAssets().open("tessdata/eng.traineddata");
            OutputStream out = new FileOutputStream(language);
            byte[] buffer = new byte[16384];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            out.close();
            in.close();
        }
        TessBaseAPI api = new TessBaseAPI();
        try {
            if (!api.init(root.getAbsolutePath(), "eng")) {
                throw new IllegalStateException("OCR language file could not be loaded");
            }
            // One block of text: a prescription is a list of lines.
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
            api.setImage(photo);
            String text = api.getUTF8Text();
            return text == null ? "" : text;
        } finally {
            api.recycle();
        }
    }
}
