package com.tsi.kidsmed.logic;

/**
 * Looks up the words of the user's language by resource name, so that text builders stay free of
 * Android and of hard-coded English. The app implements it over its resources; the tests implement
 * it over res/values/strings.xml and res/values-ta/strings.xml.
 */
public interface Words {
    /** A string resource, formatted with the arguments. */
    String text(String key, Object... args);

    /** A plural resource for the count; the count is also the first format argument. */
    String plural(String key, int count);
}
