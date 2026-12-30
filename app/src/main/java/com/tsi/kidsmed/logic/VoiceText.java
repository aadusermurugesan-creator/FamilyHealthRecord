package com.tsi.kidsmed.logic;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Text and rules for the spoken medicine alert. Pure Java so that it can be tested; the speech
 * itself is in the reminder package.
 */
public final class VoiceText {
    private static final Pattern UNIT_ML = Pattern.compile("(\\d)\\s*ml\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNIT_MG = Pattern.compile("(\\d)\\s*mg\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNIT_MCG = Pattern.compile("(\\d)\\s*(mcg|\u00b5g)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNIT_IU = Pattern.compile("(\\d)\\s*iu\\b", Pattern.CASE_INSENSITIVE);
    private static final int MAX_NAME = 60;

    private VoiceText() { }

    /**
     * Whether to speak at all: the switch is on, the phone is not on silent or vibrate and Do Not
     * Disturb is not limiting sounds. The notification still appears in every case.
     */
    public static boolean shouldSpeak(boolean switchOn, boolean ringerNormal,
            boolean interruptionsAllowed) {
        return switchOn && ringerNormal && interruptionsAllowed;
    }

    /**
     * The sentence to speak. Without medicine names it is a generic line (safe in public); with
     * them it adds the medicine and, when there is one, the dose.
     */
    public static String message(String genericTemplate, String namedTemplate, String member,
            String medicine, String dose, boolean includeNames, String language) {
        String who = clean(member);
        if (!includeNames || clean(medicine).isEmpty()) {
            return String.format(Locale.ROOT, genericTemplate, who);
        }
        String what = clean(medicine);
        String amount = clean(dose);
        if (!amount.isEmpty()) {
            what = what + ", " + amount;
        }
        return String.format(Locale.ROOT, namedTemplate, who, units(what, language));
    }

    /** "5 ml" is spoken as "5 millilitres"; engines otherwise read the letters one by one. */
    public static String units(String text, String language) {
        boolean tamil = "ta".equals(language);
        String t = UNIT_ML.matcher(text).replaceAll("$1 " + (tamil ? "\u0bae\u0bbf\u0bb2\u0bcd\u0bb2\u0bbf \u0bb2\u0bbf\u0b9f\u0bcd\u0b9f\u0bb0\u0bcd" : "millilitres"));
        t = UNIT_MG.matcher(t).replaceAll("$1 " + (tamil ? "\u0bae\u0bbf\u0bb2\u0bcd\u0bb2\u0bbf \u0b95\u0bbf\u0bb0\u0bbe\u0bae\u0bcd" : "milligrams"));
        t = UNIT_MCG.matcher(t).replaceAll("$1 " + (tamil ? "\u0bae\u0bc8\u0b95\u0bcd\u0bb0\u0bcb \u0b95\u0bbf\u0bb0\u0bbe\u0bae\u0bcd" : "micrograms"));
        t = UNIT_IU.matcher(t).replaceAll("$1 " + (tamil ? "\u0b9a\u0bb0\u0bb5\u0ba4\u0bc7\u0b9a \u0b85\u0bb2\u0b95\u0bc1\u0b95\u0bb3\u0bcd" : "international units"));
        return t;
    }

    /** One line, no control characters or stray punctuation, and not longer than a name should be. */
    static String clean(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        boolean gap = false;
        for (int i = 0; i < text.length() && out.length() < MAX_NAME; i++) {
            char c = text.charAt(i);
            if (Character.isISOControl(c) || Character.isWhitespace(c)) {
                gap = out.length() > 0;
            } else {
                if (gap) {
                    out.append(' ');
                    gap = false;
                }
                out.append(c);
            }
        }
        return out.toString();
    }
}
