package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * One findable item (document, visit, medicine, vaccination or purchase) as shown in the
 * timeline, reports and search. Only typed text is searched, never the content of images.
 */
public final class Entry {
    public enum Kind { RECORD, VISIT, MEDICINE, VACCINE, PURCHASE }

    public final Kind kind;
    public final long id;
    public long childId;
    public String date = "";
    public String title = "";
    public String subtitle = "";
    /** Document type such as "Lab report"; also set for visit, bill and vaccine photos. */
    public String docType = "";
    /** First attached file name, or empty. */
    public String file = "";
    public int attachments;
    private final StringBuilder words = new StringBuilder();

    public Entry(Kind kind, long id) {
        this.kind = kind;
        this.id = id;
    }

    /** Adds text that search should find. */
    public Entry searchable(String... values) {
        for (String value : values) {
            if (value != null && !value.isEmpty()) {
                words.append(value).append('\n');
            }
        }
        return this;
    }

    /** True for entries the Reports screen lists: documents, and anything with a photo. */
    public boolean isDocument() {
        return kind == Kind.RECORD || (kind != Kind.MEDICINE && attachments > 0);
    }

    /** Matches all words of the query against the text, type, title and date (any format). */
    public boolean matches(String query) {
        return TextMatch.search(query, words.toString(), title, docType,
                Dates.display(date), Dates.monthTitle(date), date);
    }

    /**
     * Entries matching the query, child (0 = all), kind (null = all), and, when documentsOnly,
     * having a document; newest first.
     */
    public static List<Entry> filter(List<Entry> all, String query, long childId, Kind kind,
            boolean documentsOnly, String docType) {
        List<Entry> result = new ArrayList<Entry>();
        for (Entry e : all) {
            if ((childId == 0 || e.childId == childId)
                    && (kind == null || e.kind == kind)
                    && (!documentsOnly || e.isDocument())
                    && (docType == null || docType.equals(e.docType))
                    && e.matches(query)) {
                result.add(e);
            }
        }
        Collections.sort(result, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return b.date.compareTo(a.date);
            }
        });
        return result;
    }
}
