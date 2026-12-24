package edu.itc.salesreport.ipc;

import edu.itc.salesreport.model.BranchSummary;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The one line a worker prints on stdout, for example
 * SUMMARY|branch=PNH|revenue=1355958.75|discounts=5566.50|receipts=50046
 *        |cat.Beverages=167004.45|cat.Electronics=...   (one line)
 * Lab-07 replaces this simple format with JSON.
 */
public final class SummaryLine {
    public static final String PREFIX = "SUMMARY|";

    private SummaryLine() { }

    public static String format(BranchSummary s) {
        StringBuilder sb = new StringBuilder(PREFIX);
        sb.append("branch=").append(s.branch());
        sb.append("|revenue=").append(s.revenue().toPlainString());
        sb.append("|discounts=").append(s.discounts().toPlainString());
        sb.append("|receipts=").append(s.receipts());
        new TreeMap<>(s.revenueByCategory()).forEach((cat, rev) ->
                sb.append("|cat.").append(cat).append('=')
                  .append(rev.toPlainString()));
        return sb.toString();
    }

    /** The reverse of format(). Top products and payments are not sent. */
    public static BranchSummary parse(String line) {
        if (!line.startsWith(PREFIX)) {
            throw new IllegalArgumentException("not a summary: " + line);
        }
        String branch = null;
        BigDecimal revenue = null;
        BigDecimal discounts = null;
        long receipts = -1;
        Map<String, BigDecimal> byCategory = new TreeMap<>();
        for (String part : line.substring(PREFIX.length()).split("\\|")) {
            String[] kv = part.split("=", 2);
            String key = kv[0];
            String value = kv[1];
            if (key.equals("branch")) {
                branch = value;
            } else if (key.equals("revenue")) {
                revenue = new BigDecimal(value);
            } else if (key.equals("discounts")) {
                discounts = new BigDecimal(value);
            } else if (key.equals("receipts")) {
                receipts = Long.parseLong(value);
            } else if (key.startsWith("cat.")) {
                byCategory.put(key.substring(4), new BigDecimal(value));
            }
        }
        return new BranchSummary(branch, revenue, discounts, receipts,
                Map.copyOf(byCategory), List.of(), Map.of());
    }
}
