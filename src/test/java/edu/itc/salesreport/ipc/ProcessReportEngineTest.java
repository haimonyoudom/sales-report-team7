package edu.itc.salesreport.ipc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.itc.salesreport.engine.ReportCheck;
import edu.itc.salesreport.engine.SequentialReportEngine;
import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProcessReportEngineTest {
    static final YearMonth MONTH = YearMonth.of(2026, 9);

    @TempDir
    static Path data;
    static MonthlyReport expected;

    @BeforeAll
    static void generateSmallMonth() {
        new SalesDataGenerator().generate(MONTH, 300, 42L, data);
        expected = new SequentialReportEngine().generate(MONTH, data);
    }

    @Test
    void summaryLineRoundTrip() {
        BranchSummary pnh = expected.branches().get(0);
        BranchSummary back = SummaryLine.parse(SummaryLine.format(pnh));
        assertEquals(pnh.revenue(), back.revenue());
        assertEquals(pnh.receipts(), back.receipts());
        assertEquals(pnh.revenueByCategory(), back.revenueByCategory());
    }

    @Test
    void processEngineMatchesSequential() {
        MonthlyReport r = new ProcessReportEngine().generate(MONTH, data);
        ReportCheck.requireSameTotals(expected, r); // throws if different
    }

    @Test
    void crashedWorkerDoesNotStopTheOthers() {
        ProcessReportEngine engine = new ProcessReportEngine(
                Duration.ofSeconds(30), Map.of("WORKER_FAIL", "PNH"));
        List<ProcessReportEngine.WorkerResult> results =
                engine.runWorkers(MONTH, data);
        assertFalse(results.get(0).ok());          // PNH crashed
        assertEquals(1, results.get(0).exitCode()); // uncaught exception
        assertTrue(results.get(1).ok());           // REP finished
        assertTrue(results.get(2).ok());           // BTB finished
    }

    @Test
    void hangingWorkerIsKilledAfterTheTimeout() {
        ProcessReportEngine engine = new ProcessReportEngine(
                Duration.ofSeconds(3), Map.of("WORKER_HANG", "REP"));
        List<ProcessReportEngine.WorkerResult> results =
                engine.runWorkers(MONTH, data);
        assertTrue(results.get(1).problem().startsWith("timeout"));
        assertTrue(results.get(0).ok());
        assertTrue(results.get(2).ok());
    }
}
