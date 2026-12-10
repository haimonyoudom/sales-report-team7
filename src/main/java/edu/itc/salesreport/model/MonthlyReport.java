package edu.itc.salesreport.model;

import java.time.YearMonth;
import java.util.List;

/** Immutable monthly sales report across all branches and the chain total. */
public record MonthlyReport(YearMonth month, List<BranchSummary> branches,
        BranchSummary chain, List<String> anomalies) {

    public MonthlyReport {
        branches = List.copyOf(branches);
        anomalies = List.copyOf(anomalies);
    }
}
