package com.tsi.kidsmed.logic;

import java.util.regex.Pattern;

/**
 * The file name of a shared summary: the patient's name, then the date, for example
 * "Priya_Sharma_2026-12-29.pdf". Letters of any language are kept (Tamil names stay readable);
 * everything that could act as a path or break a file system is removed.
 */
public final class ReportName {
    /** What a stored summary file may be called; also the check used when it is opened. */
    private static final Pattern SAFE =
            Pattern.compile("[\\p{L}\\p{N}_-][\\p{L}\\p{M}\\p{N}_.-]{0,119}");
    private static final int MAX_NAME = 60;
    static final String FALLBACK = "Patient";

    private ReportName() { }

    public static String fileName(String patientName, String isoDate) {
        StringBuilder out = new StringBuilder();
        String name = patientName == null ? "" : patientName.trim();
        boolean gap = false;
        for (int i = 0; i < name.length() && out.length() < MAX_NAME; i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c)
                    || Character.getType(c) == Character.NON_SPACING_MARK
                    || Character.getType(c) == Character.COMBINING_SPACING_MARK) {
                if (gap && out.length() > 0) {
                    out.append('_');
                }
                gap = false;
                out.append(c);
            } else {
                // Spaces, dots, slashes, quotes and the rest all become one separator.
                gap = true;
            }
        }
        String base = out.length() == 0 || !Character.isLetterOrDigit(out.charAt(0))
                ? FALLBACK : out.toString();
        String date = Dates.isValid(isoDate) ? isoDate : Dates.today();
        return base + "_" + date + ".pdf";
    }

    /** True for a name this class could have produced (and nothing that points elsewhere). */
    public static boolean isSafe(String name) {
        return name != null && name.endsWith(".pdf") && !name.contains("..")
                && SAFE.matcher(name).matches();
    }
}
