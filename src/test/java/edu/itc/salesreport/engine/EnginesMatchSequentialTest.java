package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnginesMatchSequentialTest {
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
    void poolWithOneThreadPerCoreMatchesSequential() {
        int cores = Runtime.getRuntime().availableProcessors();
        MonthlyReport r = new PoolReportEngine(cores).generate(MONTH, data);
        ReportCheck.requireSameTotals(expected, r);
    }

    @Test
    void virtualThreadsMatchSequential() {
        ReportEngine engine = new ExecutorReportEngine(
                Executors::newVirtualThreadPerTaskExecutor);
        ReportCheck.requireSameTotals(expected, engine.generate(MONTH, data));
    }
}
