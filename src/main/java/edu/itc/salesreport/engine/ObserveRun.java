package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.MonthlyReport;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.util.concurrent.Executors;

/**
 * Lab-06 Task 1: runs the report again and again for some seconds, so
 * that you have time to look at this process with Task Manager or top
 * and with jcmd. Usage: ObserveRun pool|virtual [seconds] [dataDir]
 */
public final class ObserveRun {
    public static void main(String[] args) {
        String mode = args.length > 0 ? args[0] : "pool";
        int seconds = args.length > 1 ? Integer.parseInt(args[1]) : 60;
        Path data = Path.of(args.length > 2 ? args[2] : "data");
        int cpus = Runtime.getRuntime().availableProcessors();

        ProcessHandle me = ProcessHandle.current();
        System.out.println("pid          " + me.pid());
        System.out.println("parent pid   "
                + me.parent().map(ProcessHandle::pid).orElse(-1L));
        System.out.println("logical CPUs " + cpus);
        System.out.println("mode         " + mode);

        ReportEngine engine;
        if (mode.equals("virtual")) {
            engine = new ExecutorReportEngine(
                    Executors::newVirtualThreadPerTaskExecutor);
        } else {
            engine = new PoolReportEngine(cpus);
        }
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        int run = 0;
        while (System.nanoTime() < end) {
            run++;
            long t0 = System.nanoTime();
            MonthlyReport r = engine.generate(YearMonth.of(2026, 9), data);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            System.out.printf("run %2d: %4d ms, revenue %s, "
                    + "java threads %d (peak %d)%n", run, ms,
                    r.chain().revenue(), threads.getThreadCount(),
                    threads.getPeakThreadCount());
        }
        System.out.println("CPU time used by this process: "
                + me.info().totalCpuDuration().orElse(Duration.ZERO).toMillis()
                + " ms");
    }
}