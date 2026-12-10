package edu.itc.salesreport.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProducerConsumerReportEngineTest {
    static final YearMonth MONTH = YearMonth.of(2026, 9);
    @TempDir static Path dataDir;
    static MonthlyReport expected;

    @BeforeAll
    static void generate() {
        new SalesDataGenerator().generate(MONTH, 300, 42L, dataDir);
        expected = new SequentialReportEngine().generate(MONTH, dataDir);
    }

    @Test
    void matchesSequentialReportAcrossRuns() {
        assertTimeoutPreemptively(Duration.ofSeconds(25), () -> {
            for (int run = 1; run <= 20; run++) {
                ProducerConsumerReportEngine engine = new ProducerConsumerReportEngine(4, 4);
                MonthlyReport actual = engine.generate(MONTH, dataDir);
                assertEquals(expected.branches(), actual.branches(),
                        "branches, run " + run);
                assertEquals(expected.chain(), actual.chain(),
                        "chain, run " + run);
                assertEquals(sorted(expected.anomalies()), sorted(actual.anomalies()),
                        "anomalies, run " + run);
            }
        });
    }

    private static List<String> sorted(List<String> list) {
        return list.stream().sorted().toList();
    }
}
