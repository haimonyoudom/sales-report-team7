package edu.itc.salesreport.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SharedTotalsReportEngineTest {
    static final YearMonth MONTH = YearMonth.of(2026, 9);
    @TempDir static Path dataDir;
    static MonthlyReport expected;

    @BeforeAll
    static void generate() {
        new SalesDataGenerator().generate(MONTH, 300, 42L, dataDir);
        expected = new SequentialReportEngine().generate(MONTH, dataDir);
    }

    @Test
    void fiftyRunsEqualTheSequentialReport() {
        for (int run = 1; run <= 50; run++) {
            SharedTotalsReportEngine engine = new SharedTotalsReportEngine(8, 4);
            MonthlyReport actual = engine.generate(MONTH, dataDir);
            assertEquals(expected.branches(), actual.branches(),
                    "branches, run " + run);
            assertEquals(expected.chain(), actual.chain(),
                    "chain, run " + run);
            assertEquals(sorted(expected.anomalies()), sorted(actual.anomalies()),
                    "anomalies, run " + run);
            assertTrue(engine.peakOpenFiles() <= 4,
                    "peak open files " + engine.peakOpenFiles());
        }
    }

    @Test
    void poolEngineFromLab04StillMatches() {
        MonthlyReport actual = new PoolReportEngine(8).generate(MONTH, dataDir);
        assertEquals(expected, actual);
    }

    private static List<String> sorted(List<String> list) {
        return list.stream().sorted().toList();
    }
}
