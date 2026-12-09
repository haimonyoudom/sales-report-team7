package edu.itc.salesreport.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.itc.salesreport.model.SaleTransaction;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RunningTotalsTest {
    static List<List<SaleTransaction>> files;
    static RunningTotals expected;

    @BeforeAll
    static void load() throws Exception {
        files = LostUpdateExperiment.loadFiles(50);
        expected = LostUpdateExperiment.baseline(files);
    }

    @Test
    void synchronizedTotalsAreAlwaysRight() throws Exception {
        checkFiftyRuns();
    }

    private void checkFiftyRuns() throws Exception {
        int wrong = 0;
        for (int run = 0; run < 50; run++) {
            RunningTotals totals = LostUpdateExperiment.create("sync");
            assertTrue(LostUpdateExperiment.runOnce(totals, files, 8),
                    "run " + run + " did not finish");
            if (!LostUpdateExperiment.sameTotals(expected, totals)) wrong++;
        }
        assertEquals(0, wrong, "sync: wrong runs out of 50");
    }
}
