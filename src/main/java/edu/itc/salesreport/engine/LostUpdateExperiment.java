package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.CsvTransactionParser;
import edu.itc.salesreport.ingest.InvalidRowException;
import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.SaleTransaction;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Runs one RunningTotals implementation from multiple worker threads.
 * Usage: LostUpdateExperiment unsafe|sync runs threads rowsPerFile
 */
public final class LostUpdateExperiment {
    static final YearMonth MONTH = YearMonth.of(2026, 9);

    private LostUpdateExperiment() {}

    public static void main(String[] args) throws Exception {
        String impl = args.length > 0 ? args[0] : "unsafe";
        int runs = args.length > 1 ? Integer.parseInt(args[1]) : 20;
        int threads = args.length > 2 ? Integer.parseInt(args[2]) : 8;
        int rowsPerFile = args.length > 3 ? Integer.parseInt(args[3]) : 50;

        List<List<SaleTransaction>> files = loadFiles(rowsPerFile);
        RunningTotals expected = baseline(files);
        System.out.println("baseline (1 thread): rows=" + expected.rows()
                + " revenue=" + expected.revenue());

        int wrong = 0;
        int hangs = 0;
        long lowestRows = Long.MAX_VALUE;
        for (int run = 1; run <= runs; run++) {
            RunningTotals totals = create(impl);
            boolean finished = runOnce(totals, files, threads);
            if (!finished) {
                hangs++;
                System.out.println("run " + run + ": HANG, no result after 10 s");
                continue;
            }
            if (!sameTotals(expected, totals)) {
                wrong++;
                if (wrong <= 3) {
                    System.out.println("run " + run + ": rows=" + totals.rows()
                            + " revenue=" + totals.revenue() + " WRONG");
                }
            }
            lowestRows = Math.min(lowestRows, totals.rows());
        }
        System.out.println(impl + ", " + threads + " threads, " + runs
                + " runs: " + wrong + " wrong, " + hangs + " hangs,"
                + " lowest rows " + lowestRows + " of " + expected.rows());
    }

    static RunningTotals create(String impl) {
        if (impl.equals("unsafe")) return new UnsafeRunningTotals();
        if (impl.equals("sync")) return new SynchronizedRunningTotals();
        if (impl.equals("atomic")) return new AtomicRunningTotals();
        throw new IllegalArgumentException("unknown: " + impl);
    }

    public static List<List<SaleTransaction>> loadFiles(int rowsPerFile)
            throws Exception {
        Path dataDir = Path.of("data", "rows-" + rowsPerFile);
        if (!Files.isDirectory(dataDir.resolve(MONTH.toString()))) {
            new SalesDataGenerator().generate(MONTH, rowsPerFile, 42L, dataDir);
        }
        CsvTransactionParser parser = new CsvTransactionParser();
        List<List<SaleTransaction>> files = new ArrayList<>();
        for (Path file : MonthFiles.files(MONTH, dataDir)) {
            List<String> lines = MonthFiles.readLines(file);
            List<SaleTransaction> rows = new ArrayList<>();
            for (int i = 1; i < lines.size(); i++) {
                try {
                    rows.add(parser.parse(lines.get(i)));
                } catch (InvalidRowException ignored) {
                    // Invalid rows are deliberately excluded from totals.
                }
            }
            files.add(rows);
        }
        return files;
    }

    public static RunningTotals baseline(List<List<SaleTransaction>> files) {
        RunningTotals totals = new UnsafeRunningTotals();
        for (List<SaleTransaction> file : files) file.forEach(totals::add);
        return totals;
    }

    public static boolean runOnce(RunningTotals totals,
            List<List<SaleTransaction>> files, int threads)
            throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(threads,
                Thread.ofPlatform().daemon().factory());
        for (List<SaleTransaction> file : files) {
            pool.submit(() -> file.forEach(totals::add));
        }
        pool.shutdown();
        return pool.awaitTermination(10, TimeUnit.SECONDS);
    }

    public static boolean sameTotals(RunningTotals a, RunningTotals b) {
        return a.rows() == b.rows()
                && a.revenue().compareTo(b.revenue()) == 0
                && a.revenueByCategory().equals(b.revenueByCategory());
    }
}
