package edu.itc.salesreport.ipc;

import edu.itc.salesreport.engine.CpuMeter;
import edu.itc.salesreport.engine.ExecutorReportEngine;
import edu.itc.salesreport.engine.PoolReportEngine;
import edu.itc.salesreport.engine.ReportCheck;
import edu.itc.salesreport.engine.ReportEngine;
import edu.itc.salesreport.engine.SequentialReportEngine;
import edu.itc.salesreport.engine.Stats;
import edu.itc.salesreport.model.MonthlyReport;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Lab-06 Task 5: the same report with four multitasking models.
 * 1 warm-up run + 5 measured runs each. Usage: ModelComparison [dataDir]
 */
public final class ModelComparison {
    public static void main(String[] args) {
        Path data = Path.of(args.length > 0 ? args[0] : "data-big");
        YearMonth month = YearMonth.of(2026, 9);
        int cores = Runtime.getRuntime().availableProcessors();

        Map<String, ReportEngine> engines = new LinkedHashMap<>();
        engines.put("sequential", new SequentialReportEngine());
        engines.put("pool-" + cores, new PoolReportEngine(cores));
        engines.put("virtual", new ExecutorReportEngine(
                Executors::newVirtualThreadPerTaskExecutor));
        engines.put("process", new ProcessReportEngine());

        MonthlyReport expected = new SequentialReportEngine()
                .generate(month, data);
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        System.out.println("model        median ms  speed-up  cpu %  "
                + "peak threads");
        long sequentialMs = 0;
        for (var entry : engines.entrySet()) {
            threads.resetPeakThreadCount();
            List<Long> times = new ArrayList<>();
            double cpu = 0;
            for (int run = 0; run <= 5; run++) {
                CpuMeter meter = CpuMeter.start();
                long t0 = System.nanoTime();
                MonthlyReport r = entry.getValue().generate(month, data);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                ReportCheck.requireSameTotals(expected, r);
                if (run > 0) {
                    times.add(ms);
                    cpu += meter.utilisation() / 5;
                }
            }
            long median = Stats.median(times);
            if (sequentialMs == 0) {
                sequentialMs = median;
            }
            System.out.printf("%-12s %9d %8.2fx %6.1f %13d%n", entry.getKey(),
                    median, (double) sequentialMs / median, cpu * 100,
                    threads.getPeakThreadCount());
        }
    }
}