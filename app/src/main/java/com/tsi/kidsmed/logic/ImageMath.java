package com.tsi.kidsmed.logic;

/** Down-sampling arithmetic for image decoding. */
public final class ImageMath {
    private ImageMath() { }

    /** Smallest power of two that brings the longer side to maxSide or less. */
    public static int sampleSize(int width, int height, int maxSide) {
        int sample = 1;
        int longest = Math.max(width, height);
        while (longest / sample > maxSide) {
            sample *= 2;
        }
        return sample;
    }
}
