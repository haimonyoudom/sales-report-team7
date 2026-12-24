package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Lab-06 Task 3: the normal (CPU-bound) report run with different pool
 * sizes. Usage: CpuBenchmark [dataDir]
 */
public final class CpuBenchmark {
    public static void main(String[] args) {
        Path data = Path.of(args.length > 0 ? args[0] : "data-big");
        YearMonth month = YearMonth.of(2026, 9);
        int cores = Runtime.getRuntime().availableProcessors();
        MonthlyReport expected = new SequentialReportEngine()
                .generate(month, data);

        List<Integer> sizes = List.of(1, 2, 4, 8, cores, 2 * cores, 8 * cores);
        System.out.printf("logical CPUs: %d%n", cores);
        System.out.println("engine        median ms  speed-up  cpu %");
        long oneThreadMs = 0;
        for (int size : sizes) {
            ReportEngine engine = new PoolReportEngine(size);
            Result r = measure(engine, month, data, expected);
            if (size == 1) {
                oneThreadMs = r.medianMs();
            }
            System.out.printf("pool-%-8d %9d %8.2fx %6.1f%n", size,
                    r.medianMs(), (double) oneThreadMs / r.medianMs(),
                    r.cpu() * 100);
        }
        ReportEngine virtual = new ExecutorReportEngine(
                Executors::newVirtualThreadPerTaskExecutor);
        Result r = measure(virtual, month, data, expected);
        System.out.printf("virtual       %9d %8.2fx %6.1f%n", r.medianMs(),
                (double) oneThreadMs / r.medianMs(), r.cpu() * 100);
    }

    record Result(long medianMs, double cpu) { }

    /** 1 warm-up run, then 5 measured runs; totals must stay correct. */
    static Result measure(ReportEngine engine, YearMonth month, Path data,
                          MonthlyReport expected) {
        List<Long> times = new ArrayList<>();
        double cpu = 0;
        for (int run = 0; run <= 5; run++) {         // run 0 = warm-up
            CpuMeter meter = CpuMeter.start();
            long t0 = System.nanoTime();
            MonthlyReport report = engine.generate(month, data);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            ReportCheck.requireSameTotals(expected, report);
            if (run > 0) {
                times.add(ms);
                cpu += meter.utilisation() / 5;
            }
        }
        return new Result(Stats.median(times), cpu);
    }
}
