package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.SaleTransaction;
import java.util.Arrays;
import java.util.List;

/**
 * Times the two thread-safe RunningTotals with 1, 2, 4 and 8 threads:
 * 1 warm-up run, then 5 measured runs, prints the median.
 * Usage: TotalsTiming rowsPerFile
 */
public final class TotalsTiming {
    public static void main(String[] args) throws Exception {
        int rowsPerFile = args.length > 0 ? Integer.parseInt(args[0]) : 2000;
        List<List<SaleTransaction>> files = LostUpdateExperiment.loadFiles(rowsPerFile);
        RunningTotals expected = LostUpdateExperiment.baseline(files);
        System.out.println("rows=" + expected.rows()
                + " cores=" + Runtime.getRuntime().availableProcessors());
        System.out.println("impl     threads  median ms  all runs");
        for (String impl : new String[] {"sync", "atomic"}) {
            for (int threads : new int[] {1, 2, 4, 8}) {
                time(impl, threads, files, expected);
            }
        }
    }

    static void time(String impl, int threads, List<List<SaleTransaction>> files,
                     RunningTotals expected) throws InterruptedException {
        LostUpdateExperiment.runOnce(LostUpdateExperiment.create(impl), files, threads); // warm-up
        long[] ms = new long[5];
        for (int i = 0; i < ms.length; i++) {
            RunningTotals totals = LostUpdateExperiment.create(impl);
            long start = System.nanoTime();
            LostUpdateExperiment.runOnce(totals, files, threads);
            ms[i] = (System.nanoTime() - start) / 1_000_000;
            if (!LostUpdateExperiment.sameTotals(expected, totals)) {
                throw new AssertionError(impl + " gave wrong totals");
            }
        }
        Arrays.sort(ms);
        System.out.printf("%-8s %7d %10d  %s%n", impl, threads, ms[2], Arrays.toString(ms));
    }
}
