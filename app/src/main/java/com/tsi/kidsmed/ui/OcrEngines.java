package com.tsi.kidsmed.ui;

/** Finds the optional OCR engine. Returns null when this build does not include one. */
final class OcrEngines {

    private OcrEngines() { }

    static OcrEngine get() {
        try {
            return (OcrEngine) Class.forName("com.tsi.kidsmed.ui.TesseractOcr").newInstance();
        } catch (Throwable notIncluded) {
            return null;
        }
    }
}
