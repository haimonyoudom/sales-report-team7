package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.MonthlyReport;
import java.util.ArrayList;
import java.util.List;

/** Checks the totals that every engine in this lab must get right. */
public final class ReportCheck {
    private ReportCheck() { }

    /**
     * Compares revenue, discounts, receipts and revenue by category of
     * every branch and of the chain. Throws AssertionError if different.
     */
    public static void requireSameTotals(MonthlyReport expected,
                                         MonthlyReport actual) {
        List<BranchSummary> e = new ArrayList<>(expected.branches());
        List<BranchSummary> a = new ArrayList<>(actual.branches());
        e.add(expected.chain());
        a.add(actual.chain());
        if (e.size() != a.size()) {
            throw new AssertionError("different number of branches");
        }
        for (int i = 0; i < e.size(); i++) {
            BranchSummary x = e.get(i);
            BranchSummary y = a.get(i);
            boolean same = x.branch().equals(y.branch())
                    && x.revenue().equals(y.revenue())
                    && x.discounts().equals(y.discounts())
                    && x.receipts() == y.receipts()
                    && x.revenueByCategory().equals(y.revenueByCategory());
            if (!same) {
                throw new AssertionError("totals differ for " + x.branch()
                        + ": expected " + x + " but got " + y);
            }
        }
    }
}
