package com.tsi.kidsmed.logic;

/** Makes a stored phone number safe to hand to the dialler. */
public final class PhoneNumber {
    private PhoneNumber() { }

    /**
     * Keeps digits, spaces and one leading plus. Everything else is dropped, so a stored value such
     * as "*#06#" or "*21*5551234#" can never reach the dialler as a service (USSD) code.
     *
     * @return the dialable number, or "" when there is nothing to dial
     */
    public static String dialable(String stored) {
        if (stored == null) {
            return "";
        }
        String trimmed = stored.trim();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c >= '0' && c <= '9') {
                out.append(c);
            } else if (c == '+' && out.length() == 0) {
                out.append(c);
            } else if (c == ' ' && out.length() > 0) {
                out.append(c);
            }
        }
        String result = out.toString().trim();
        boolean hasDigit = false;
        for (int i = 0; i < result.length(); i++) {
            hasDigit |= Character.isDigit(result.charAt(i));
        }
        return hasDigit ? result : "";
    }
}
