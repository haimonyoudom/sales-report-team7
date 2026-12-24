package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Lab-06 Task 2: an I/O-heavy report run. Every page of 500 rows waits
 * 20 ms (slow storage). Usage: IoBenchmark pool-4|pool-16|...|virtual [data]
 */
public final class IoBenchmark {
    record Page(Path file, int number) { }
    record PageResult(BranchTotals totals, long latencyMs) { }

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "virtual";
        Path data = Path.of(args.length > 1 ? args[1] : "data");
        YearMonth month = YearMonth.of(2026, 9);
        SlowStorage storage = new SlowStorage(Duration.ofMillis(20));

        List<Page> pages = new ArrayList<>();
        for (String branch : SalesDataGenerator.BRANCHES) {
            for (Path file : DataFiles.files(month, data, branch)) {
                for (int p = 0; p < storage.pageCount(file); p++) {
                    pages.add(new Page(file, p));
                }
            }
        }
        BigDecimal expected = new SequentialReportEngine()
                .generate(month, data).chain().revenue();

        List<Long> wallTimes = new ArrayList<>();
        List<Long> latencies = new ArrayList<>();
        double cpu = 0;
        for (int run = 0; run <= 5; run++) {          // run 0 = warm-up
            CpuMeter meter = CpuMeter.start();
            long t0 = System.nanoTime();
            List<PageResult> results = runOnce(mode, pages, storage);
            long wallMs = (System.nanoTime() - t0) / 1_000_000;

            BranchTotals all = new BranchTotals();
            for (PageResult r : results) {
                all.merge(r.totals());
            }
            if (all.revenue().compareTo(expected) != 0) {
                throw new AssertionError(all.revenue() + " != " + expected);
            }
            if (run > 0) {
                wallTimes.add(wallMs);
                for (PageResult r : results) {
                    latencies.add(r.latencyMs());
                }
                cpu += meter.utilisation() / 5;
            }
        }
        long median = Stats.median(wallTimes);
        System.out.printf("%-9s pages=%d median=%5d ms %6.0f pages/s"
                + "  latency p50=%4d p95=%4d ms  cpu=%4.1f %%%n",
                mode, pages.size(), median, pages.size() * 1000.0 / median,
                Stats.percentile(latencies, 50),
                Stats.percentile(latencies, 95), cpu * 100);
    }

    static ExecutorService executor(String mode) {
        if (mode.equals("virtual")) {
            return Executors.newVirtualThreadPerTaskExecutor();
        }
        int size = Integer.parseInt(mode.substring("pool-".length()));
        return Executors.newFixedThreadPool(size);
    }

    static List<PageResult> runOnce(String mode, List<Page> pages,
            SlowStorage storage) throws Exception {
        List<Future<PageResult>> futures = new ArrayList<>();
        try (ExecutorService executor = executor(mode)) {
            for (Page page : pages) {
                long submitted = System.nanoTime();
                futures.add(executor.submit(() -> {
                    List<String> rows =
                            storage.readPage(page.file(), page.number());
                    BranchTotals totals = BranchTotals.fromRows(rows);
                    long latency = (System.nanoTime() - submitted) / 1_000_000;
                    return new PageResult(totals, latency);
                }));
            }
        } // close() waits until every task has finished
        List<PageResult> results = new ArrayList<>();
        for (Future<PageResult> f : futures) {
            results.add(f.get());
        }
        return results;
    }
}