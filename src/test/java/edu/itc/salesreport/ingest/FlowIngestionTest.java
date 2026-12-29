package edu.itc.salesreport.ingest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.itc.salesreport.engine.SequentialReportEngine;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FlowIngestionTest {
    @TempDir
    Path data;

    @Test
    void flowGivesTheSequentialTotalsWithABoundedBuffer() throws Exception {
        YearMonth month = YearMonth.of(2026, 9);
        new SalesDataGenerator().generate(month, 300, 42L, data);
        MonthlyReport expected = new SequentialReportEngine()
                .generate(month, data);

        FlowIngestion.Result r = FlowIngestion.withFlow(
                FlowIngestion.allFiles(month, data), 32, 8);

        assertEquals(expected.chain().revenue(), r.totals().revenue());
        assertTrue(r.maxBuffered() <= 32 + 8,
                "buffer must stay bounded");
    }
}
