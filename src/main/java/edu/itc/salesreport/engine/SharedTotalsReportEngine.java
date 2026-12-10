package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.CsvTransactionParser;
import edu.itc.salesreport.ingest.InvalidRowException;
import edu.itc.salesreport.ingest.TransactionParser;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lab-05 output: one task per file, all tasks of a branch add their rows
 * to ONE shared, thread-safe SharedBranchTotals.
 * A CountDownLatch tells the main thread that every task is done;
 * a Semaphore allows at most maxOpenFiles files to be read at once.
 */
public final class SharedTotalsReportEngine implements ReportEngine {
    private final TransactionParser parser = new CsvTransactionParser();
    private final int threads;
    private final Semaphore openFiles;
    private final AtomicInteger open = new AtomicInteger();
    private final AtomicInteger peakOpen = new AtomicInteger();

    public SharedTotalsReportEngine(int threads, int maxOpenFiles) {
        this.threads = threads;
        this.openFiles = new Semaphore(maxOpenFiles);
    }

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        List<Path> files = MonthFiles.files(month, dataDir);
        Map<String, SharedBranchTotals> branches = new ConcurrentHashMap<>();
        ConcurrentLinkedQueue<String> invalidRows = new ConcurrentLinkedQueue<>();
        CountDownLatch done = new CountDownLatch(files.size());
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (Path file : files) {
                pool.submit(() -> {
                    try {
                        readFile(file, branches, invalidRows);
                    } catch (Exception e) {
                        invalidRows.add("failed " + file.getFileName() + ": " + e);
                    } finally {
                        done.countDown();
                    }
                });
            }
            if (!done.await(60, TimeUnit.SECONDS)) {
                throw new IllegalStateException("tasks did not finish");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } finally {
            pool.shutdown();
        }
        // all tasks are done: copy the shared totals and build the report
        Map<String, BranchAccumulator> copies = new TreeMap<>();
        branches.forEach((b, totals) -> copies.put(b, totals.copy()));
        List<String> sortedInvalid = invalidRows.stream().sorted().toList();
        return ReportAssembler.assemble(month, copies, sortedInvalid);
    }

    private void readFile(Path file,
            Map<String, SharedBranchTotals> branches,
            ConcurrentLinkedQueue<String> invalidRows) throws InterruptedException {
        String name = file.getFileName().toString();
        // one shared object per branch, created only once (atomic)
        SharedBranchTotals totals = branches.computeIfAbsent(
                MonthFiles.branchOf(file), b -> new SharedBranchTotals());
        List<String> lines;
        openFiles.acquire();
        try {
            int now = open.incrementAndGet();
            peakOpen.accumulateAndGet(now, Math::max);
            lines = MonthFiles.readLines(file);
        } finally {
            open.decrementAndGet();
            openFiles.release();
        }
        for (int i = 1; i < lines.size(); i++) {
            try {
                totals.add(parser.parse(lines.get(i)));
            } catch (InvalidRowException e) {
                invalidRows.add("invalid row " + name + ":" + (i + 1));
            }
        }
    }

    /** Highest number of files that were open at the same time. */
    public int peakOpenFiles() {
        return peakOpen.get();
    }
}
