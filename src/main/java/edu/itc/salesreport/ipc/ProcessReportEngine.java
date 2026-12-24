package edu.itc.salesreport.ipc;

import edu.itc.salesreport.engine.ReportEngine;
import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.MonthlyReport;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Lab-06 output: one child JVM (WorkerMain) per branch. The parent
 * reads each child's SUMMARY line and its exit code, then merges.
 */
public final class ProcessReportEngine implements ReportEngine {

    /** What we learned about one worker process. */
    public record WorkerResult(String branch, long pid, int exitCode,
                               BranchSummary summary, String problem) {
        public boolean ok() {
            return summary != null;
        }
    }

    /** A started worker and the future that collects its stdout. */
    record Running(String branch, Process process,
                   CompletableFuture<List<String>> stdout) { }

    private static final Executor VIRTUAL = task -> Thread.ofVirtual().start(task);

    private final Duration timeout;
    private final Map<String, String> extraEnv;

    public ProcessReportEngine() {
        this(Duration.ofSeconds(60), Map.of());
    }

    /** extraEnv is added to each child's environment (fault drills). */
    public ProcessReportEngine(Duration timeout, Map<String, String> extraEnv) {
        this.timeout = timeout;
        this.extraEnv = extraEnv;
    }

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        List<BranchSummary> branches = new ArrayList<>();
        for (WorkerResult r : runWorkers(month, dataDir)) {
            if (!r.ok()) {
                throw new IllegalStateException(r.branch()
                        + " worker failed: " + r.problem());
            }
            branches.add(r.summary());
        }
        return new MonthlyReport(month, List.copyOf(branches),
                chainOf(branches), List.of());
    }

    /** Starts all workers first (they run at the same time), then waits. */
    public List<WorkerResult> runWorkers(YearMonth month, Path dataDir) {
        List<Running> running = new ArrayList<>();
        for (String branch : SalesDataGenerator.BRANCHES) {
            running.add(start(branch, month, dataDir));
        }
        List<WorkerResult> results = new ArrayList<>();
        for (Running r : running) {
            results.add(finish(r));
        }
        return results;
    }

    Running start(String branch, YearMonth month, Path dataDir) {
        String java = Path.of(System.getProperty("java.home"), "bin", "java")
                .toString();
        ProcessBuilder pb = new ProcessBuilder(
                java,
                "-cp", System.getProperty("java.class.path"),
                WorkerMain.class.getName(),
                branch,
                month.toString(),
                dataDir.toString());
        pb.environment().putAll(extraEnv);
        pb.redirectError(ProcessBuilder.Redirect.INHERIT); // logs to console
        try {
            Process p = pb.start();
            // read stdout on its own thread, so a full pipe never blocks
            CompletableFuture<List<String>> stdout =
                    CompletableFuture.supplyAsync(() -> readLines(p), VIRTUAL);
            return new Running(branch, p, stdout);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot start worker " + branch, e);
        }
    }

    WorkerResult finish(Running r) {
        Process p = r.process();
        try {
            boolean ended = p.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!ended) {
                p.destroyForcibly();
                int killCode = p.waitFor();
                return new WorkerResult(r.branch(), p.pid(), killCode, null,
                        "timeout after " + timeout.toSeconds() + " s");
            }
            int code = p.exitValue();
            String line = null;
            for (String l : r.stdout().join()) {
                if (l.startsWith(SummaryLine.PREFIX)) {
                    line = l;
                }
            }
            if (code != 0 || line == null) {
                return new WorkerResult(r.branch(), p.pid(), code, null,
                        "exit code " + code);
            }
            return new WorkerResult(r.branch(), p.pid(), code,
                    SummaryLine.parse(line), "");
        } catch (InterruptedException e) {
            p.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static List<String> readLines(Process p) {
        try (BufferedReader out = p.inputReader()) {
            return out.readAllLines();
        } catch (IOException e) {
            return List.of(); // the child was killed: no output
        }
    }

    static BranchSummary chainOf(List<BranchSummary> branches) {
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal discounts = BigDecimal.ZERO;
        long receipts = 0;
        Map<String, BigDecimal> byCategory = new TreeMap<>();
        for (BranchSummary b : branches) {
            revenue = revenue.add(b.revenue());
            discounts = discounts.add(b.discounts());
            receipts += b.receipts();
            b.revenueByCategory().forEach((k, v) ->
                    byCategory.merge(k, v, BigDecimal::add));
        }
        return new BranchSummary("CHAIN", revenue, discounts, receipts,
                Map.copyOf(byCategory), List.of(), Map.of());
    }

    /** Usage: ProcessReportEngine [dataDir]. Try WORKER_FAIL=PNH. */
    public static void main(String[] args) {
        Path data = Path.of(args.length > 0 ? args[0] : "data");
        ProcessReportEngine engine = new ProcessReportEngine(
                Duration.ofSeconds(10), Map.of());
        System.out.println("parent pid " + ProcessHandle.current().pid());
        long t0 = System.nanoTime();
        List<WorkerResult> results =
                engine.runWorkers(YearMonth.of(2026, 9), data);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        for (WorkerResult r : results) {
            if (r.ok()) {
                System.out.printf("%s pid %d exit %d revenue %s%n", r.branch(),
                        r.pid(), r.exitCode(), r.summary().revenue());
            } else {
                System.out.printf("%s pid %d FAILED: %s%n", r.branch(),
                        r.pid(), r.problem());
            }
        }
        System.out.println("3 workers finished in " + ms + " ms");
    }
}
