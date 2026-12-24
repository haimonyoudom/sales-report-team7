package edu.itc.salesreport.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small helpers for measurement tables. */
public final class Stats {
    private Stats() { }

    /** The middle value after sorting (for 5 runs: the 3rd smallest). */
    public static long median(List<Long> values) {
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get(sorted.size() / 2);
    }

    /** p in (0, 100]: the value below which p % of the samples fall. */
    public static long percentile(List<Long> values, double p) {
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int rank = (int) Math.ceil(p / 100.0 * sorted.size());
        return sorted.get(Math.max(0, rank - 1));
    }
}
