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
import java.util.concurrent.Future;
import java.util.function.Supplier;

/**
 * Same structure as PoolReportEngine (one task per day file, merge after
 * all futures), but YOU choose the executor, for example
 * new ExecutorReportEngine(Executors::newVirtualThreadPerTaskExecutor).
 */
public final class ExecutorReportEngine implements ReportEngine {
    private final Supplier<ExecutorService> executorFactory;

    public ExecutorReportEngine(Supplier<ExecutorService> executorFactory) {
        this.executorFactory = executorFactory;
    }

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        Map<String, List<Future<BranchTotals>>> futures = new LinkedHashMap<>();
        try (ExecutorService executor = executorFactory.get()) {
            for (String branch : SalesDataGenerator.BRANCHES) {
                List<Future<BranchTotals>> list = new ArrayList<>();
                for (Path file : DataFiles.files(month, dataDir, branch)) {
                    list.add(executor.submit(() -> DataFiles.totalsOf(file)));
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
