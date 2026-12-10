package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.CsvTransactionParser;
import edu.itc.salesreport.ingest.InvalidRowException;
import edu.itc.salesreport.ingest.TransactionParser;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Lab-04 thread-pool engine: each file task accumulates into its own private
 * BranchAccumulator (no sharing), and the main thread merges the results.
 */
public final class PoolReportEngine implements ReportEngine {
    private record FileResult(String branch, BranchAccumulator acc, List<String> invalid) {}

    private final TransactionParser parser = new CsvTransactionParser();
    private final int threads;

    public PoolReportEngine(int threads) {
        this.threads = threads;
    }

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        List<Path> files = MonthFiles.files(month, dataDir);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<FileResult>> futures = new ArrayList<>(files.size());
            for (Path file : files) {
                futures.add(pool.submit(() -> processFile(file)));
            }
            Map<String, BranchAccumulator> branches = new TreeMap<>();
            List<String> invalidRows = new ArrayList<>();
            for (Future<FileResult> f : futures) {
                FileResult r = f.get();
                branches.computeIfAbsent(r.branch(), b -> new BranchAccumulator())
                        .merge(r.acc());
                invalidRows.addAll(r.invalid());
            }
            return ReportAssembler.assemble(month, branches,
                    invalidRows.stream().sorted().toList());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        } finally {
            pool.shutdown();
        }
    }

    private FileResult processFile(Path file) {
        String name = file.getFileName().toString();
        String branch = MonthFiles.branchOf(file);
        BranchAccumulator acc = new BranchAccumulator();
        List<String> invalid = new ArrayList<>();
        List<String> lines = MonthFiles.readLines(file);
        for (int i = 1; i < lines.size(); i++) {
            try {
                acc.add(parser.parse(lines.get(i)));
            } catch (InvalidRowException e) {
                invalid.add("invalid row " + name + ":" + (i + 1));
            }
        }
        return new FileResult(branch, acc, invalid);
    }
}
