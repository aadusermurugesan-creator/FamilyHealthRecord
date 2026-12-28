package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Groups dated records by month, newest month and newest record first. */
public final class MonthGrouper {

    /** Anything that has an ISO date. */
    public interface Dated {
        String date();
    }

    private MonthGrouper() { }

    /** Keys are month titles in display order. */
    public static <T extends Dated> Map<String, List<T>> group(List<T> items) {
        List<T> sorted = new ArrayList<T>(items);
        Collections.sort(sorted, new Comparator<T>() {
            @Override
            public int compare(T a, T b) {
                return b.date().compareTo(a.date());
            }
        });
        Map<String, List<T>> groups = new LinkedHashMap<String, List<T>>();
        for (T item : sorted) {
            String title = Dates.monthTitle(item.date());
            List<T> group = groups.get(title);
            if (group == null) {
                group = new ArrayList<T>();
                groups.put(title, group);
            }
            group.add(item);
        }
        return groups;
    }
}
