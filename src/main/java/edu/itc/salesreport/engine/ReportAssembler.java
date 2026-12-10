package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.MonthlyReport;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Builds an immutable MonthlyReport from per-branch accumulators. */
public final class ReportAssembler {
    private ReportAssembler() {}

    public static MonthlyReport assemble(YearMonth month,
            Map<String, BranchAccumulator> byBranch, List<String> anomalies) {
        Map<String, BranchAccumulator> sorted = new TreeMap<>(byBranch);
        List<BranchSummary> branches = new ArrayList<>(sorted.size());
        BranchAccumulator chain = new BranchAccumulator();
        for (Map.Entry<String, BranchAccumulator> entry : sorted.entrySet()) {
            branches.add(entry.getValue().toSummary(entry.getKey()));
            chain.merge(entry.getValue());
        }
        return new MonthlyReport(month, branches, chain.toSummary("CHAIN"), anomalies);
    }
}
