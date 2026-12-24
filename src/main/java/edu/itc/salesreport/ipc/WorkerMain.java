package edu.itc.salesreport.ipc;

import edu.itc.salesreport.engine.BranchTotals;
import edu.itc.salesreport.engine.DataFiles;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.util.List;

/**
 * A worker process for ONE branch:
 *   java -cp target/classes edu.itc.salesreport.ipc.WorkerMain PNH 2026-09 data
 * stdout: exactly one SUMMARY line. stderr: log messages.
 * Exit codes: 0 ok, 1 crash (uncaught exception), 2 wrong arguments,
 *             3 no data files for this branch.
 */
public final class WorkerMain {
    public static final int EXIT_USAGE = 2;
    public static final int EXIT_NO_DATA = 3;

    public static void main(String[] args) throws InterruptedException {
        if (args.length != 3) {
            System.err.println("usage: WorkerMain BRANCH yyyy-MM dataDir");
            System.exit(EXIT_USAGE);
        }
        String branch = args[0];
        YearMonth month = YearMonth.parse(args[1]);
        Path dataDir = Path.of(args[2]);
        long pid = ProcessHandle.current().pid();
        System.err.println("[worker " + pid + "] " + branch + " started");

        failIfAsked(branch);
        List<Path> files = DataFiles.files(month, dataDir, branch);
        if (files.isEmpty()) {
            System.err.println("[worker " + pid + "] no files for " + branch);
            System.exit(EXIT_NO_DATA);
        }
        BranchTotals totals = new BranchTotals();
        for (Path file : files) {
            totals.merge(DataFiles.totalsOf(file));
        }
        System.out.println(SummaryLine.format(totals.toSummary(branch)));
        System.err.println("[worker " + pid + "] " + branch + " done, "
                + totals.rows() + " rows");
        // main returns normally: the exit code is 0
    }

    /** Fault drills: WORKER_FAIL=PNH crashes, WORKER_HANG=PNH never ends. */
    static void failIfAsked(String branch) throws InterruptedException {
        if (branch.equals(System.getenv("WORKER_FAIL"))) {
            throw new IllegalStateException("simulated crash in " + branch);
        }
        if (branch.equals(System.getenv("WORKER_HANG"))) {
            Thread.sleep(Duration.ofHours(1));
        }
    }
}
