package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.MonthlyReport;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds the MonthlyReport from one BranchTotals per branch. */
public final class ReportAssembler {
    private ReportAssembler() { }

    public static MonthlyReport assemble(YearMonth month,
                                         Map<String, BranchTotals> perBranch) {
        List<BranchSummary> branches = new ArrayList<>();
        List<String> anomalies = new ArrayList<>();
        BranchTotals chain = new BranchTotals();
        perBranch.forEach((branch, totals) -> {
            branches.add(totals.toSummary(branch));
            if (totals.invalidRows() > 0) {
                anomalies.add(branch + ": " + totals.invalidRows()
                        + " invalid rows");
            }
            chain.merge(totals);
        });
        return new MonthlyReport(month, List.copyOf(branches),
                chain.toSummary("CHAIN"), List.copyOf(anomalies));
    }
}
