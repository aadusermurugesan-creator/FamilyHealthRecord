package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Names and keeping rules for the automatic backup versions in the chosen folder. Only files
 * with the exact pattern made by this app are ever counted or removed; anything else in the
 * folder is left alone.
 */
public final class BackupVersions {
    public static final int KEEP = 3;
    private static final Pattern OURS = Pattern.compile(
            "FamilyHealthRecord-auto-(\\d{8})-(\\d{6})(?: \\(\\d+\\))?\\.fhrbackup");

    private BackupVersions() { }

    /** File name for a backup made at the given local time. */
    public static String name(int year, int month, int day, int hour, int minute, int second) {
        return String.format(java.util.Locale.ROOT,
                "FamilyHealthRecord-auto-%04d%02d%02d-%02d%02d%02d.fhrbackup",
                year, month, day, hour, minute, second);
    }

    public static boolean isOurs(String name) {
        return name != null && OURS.matcher(name).matches();
    }

    /** "2026-12-17 14:09" for one of our names, or "" otherwise. */
    public static String stamp(String name) {
        Matcher m = name == null ? null : OURS.matcher(name);
        if (m == null || !m.matches()) {
            return "";
        }
        String d = m.group(1);
        String t = m.group(2);
        return d.substring(0, 4) + "-" + d.substring(4, 6) + "-" + d.substring(6, 8) + " "
                + t.substring(0, 2) + ":" + t.substring(2, 4);
    }

    /** Our names, newest first. */
    public static List<String> newestFirst(List<String> names) {
        List<String> ours = new ArrayList<String>();
        for (String name : names) {
            if (isOurs(name)) {
                ours.add(name);
            }
        }
        // The stamp is fixed-width, so the text order is the time order.
        Collections.sort(ours, Collections.reverseOrder(new java.util.Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return key(a).compareTo(key(b));
            }
        }));
        return ours;
    }

    /**
     * Names to delete once {@code newest} has been written and verified: every version of ours
     * beyond the newest {@link #KEEP}. The new file is never among them, and nothing is deleted
     * unless it is in the list of names given.
     */
    public static List<String> toDelete(List<String> names, String newest) {
        List<String> ordered = newestFirst(names);
        List<String> result = new ArrayList<String>();
        for (int i = KEEP; i < ordered.size(); i++) {
            if (!ordered.get(i).equals(newest)) {
                result.add(ordered.get(i));
            }
        }
        return result;
    }

    private static String key(String name) {
        Matcher m = OURS.matcher(name);
        m.matches();
        return m.group(1) + m.group(2) + name;
    }
}
