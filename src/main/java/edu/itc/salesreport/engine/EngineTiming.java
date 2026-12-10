package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.Arrays;

/**
 * Times three engines on the same month: 1 warm-up run, then 5 measured
 * runs, prints the median. Usage: EngineTiming rowsPerFile threads
 */
public final class EngineTiming {
    public static void main(String[] args) throws Exception {
        int rowsPerFile = args.length > 0 ? Integer.parseInt(args[0]) : 2000;
        int threads = args.length > 1 ? Integer.parseInt(args[1]) : 8;
        YearMonth month = YearMonth.of(2026, 9);
        Path dataDir = Path.of("data", "rows-" + rowsPerFile);
        if (!Files.isDirectory(dataDir.resolve(month.toString()))) {
            new SalesDataGenerator().generate(month, rowsPerFile, 42L, dataDir);
        }
        System.out.println("rows=" + 90L * rowsPerFile + " threads=" + threads
                + " cores=" + Runtime.getRuntime().availableProcessors());
        MonthlyReport expected = new SequentialReportEngine().generate(month, dataDir);
        SharedTotalsReportEngine shared = new SharedTotalsReportEngine(threads, 4);
        ReportEngine[] engines = {
                new SequentialReportEngine(),
                new PoolReportEngine(threads),
                shared
        };
        for (ReportEngine engine : engines) {
            engine.generate(month, dataDir); // warm-up
            long[] ms = new long[5];
            boolean same = true;
            for (int i = 0; i < ms.length; i++) {
                long start = System.nanoTime();
                MonthlyReport r = engine.generate(month, dataDir);
                ms[i] = (System.nanoTime() - start) / 1_000_000;
                same &= r.chain().equals(expected.chain());
            }
            Arrays.sort(ms);
            System.out.printf("%-26s median %4d ms  runs %s  same=%b%n",
                    engine.getClass().getSimpleName(), ms[2], Arrays.toString(ms), same);
        }
        System.out.println("peak open files (SharedTotalsReportEngine): "
                + shared.peakOpenFiles());
    }
}
