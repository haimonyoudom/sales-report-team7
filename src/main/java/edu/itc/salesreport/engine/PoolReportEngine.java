package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Lab-04 output: a fixed pool of threads, one task per day file.
 * Each task returns its own BranchTotals; we merge after all futures.
 */
public final class PoolReportEngine implements ReportEngine {
    private final int threads;

    public PoolReportEngine(int threads) {
        this.threads = threads;
    }

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        Map<String, List<Future<BranchTotals>>> futures = new LinkedHashMap<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (String branch : SalesDataGenerator.BRANCHES) {
                List<Future<BranchTotals>> list = new ArrayList<>();
                for (Path file : DataFiles.files(month, dataDir, branch)) {
                    list.add(pool.submit(() -> DataFiles.totalsOf(file)));
                }
                futures.put(branch, list);
            }
            Map<String, BranchTotals> perBranch = new LinkedHashMap<>();
            for (var entry : futures.entrySet()) {
                BranchTotals totals = new BranchTotals();
                for (Future<BranchTotals> f : entry.getValue()) {
                    totals.merge(f.get());
                }
                perBranch.put(entry.getKey(), totals);
            }
            return ReportAssembler.assemble(month, perBranch);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("a file task failed", e.getCause());
        }
    }
}
