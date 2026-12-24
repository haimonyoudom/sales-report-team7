package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;

/** The baseline: one thread, one file after the other. */
public final class SequentialReportEngine implements ReportEngine {
    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        Map<String, BranchTotals> perBranch = new LinkedHashMap<>();
        for (String branch : SalesDataGenerator.BRANCHES) {
            BranchTotals totals = new BranchTotals();
            for (Path file : DataFiles.files(month, dataDir, branch)) {
                totals.merge(DataFiles.totalsOf(file));
            }
            perBranch.put(branch, totals);
        }
        return ReportAssembler.assemble(month, perBranch);
    }

    /** Usage: SequentialReportEngine [yyyy-MM] [dataDir] */
    public static void main(String[] args) {
        YearMonth month = YearMonth.parse(args.length > 0 ? args[0] : "2026-09");
        Path dir = Path.of(args.length > 1 ? args[1] : "data");
        long t0 = System.nanoTime();
        MonthlyReport r = new SequentialReportEngine().generate(month, dir);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        r.branches().forEach(b -> System.out.printf(
                "%s revenue=%s receipts=%d%n", b.branch(), b.revenue(),
                b.receipts()));
        System.out.printf("CHAIN revenue=%s %s in %d ms%n",
                r.chain().revenue(), r.anomalies(), ms);
    }
}
