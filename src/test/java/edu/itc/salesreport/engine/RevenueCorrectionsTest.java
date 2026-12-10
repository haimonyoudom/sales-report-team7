package edu.itc.salesreport.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.math.BigDecimal;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class RevenueCorrectionsTest {
    @Test
    void oppositeMovesFinishAndKeepTheSum() {
        BranchLedger pnh = new BranchLedger("PNH", new BigDecimal("1000.00"));
        BranchLedger rep = new BranchLedger("REP", new BigDecimal("1000.00"));
        BigDecimal one = new BigDecimal("1.00");

        // fails (instead of hanging forever) if the threads deadlock
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            Thread a = new Thread(() -> {
                for (int i = 0; i < 100_000; i++) {
                    RevenueCorrections.move(pnh, rep, one);
                }
            });
            Thread b = new Thread(() -> {
                for (int i = 0; i < 100_000; i++) {
                    RevenueCorrections.move(rep, pnh, one);
                }
            });
            a.setDaemon(true); // a deadlocked daemon thread cannot
            b.setDaemon(true); // stop the JVM from exiting
            a.start();
            b.start();
            a.join();
            b.join();
        });

        assertEquals(new BigDecimal("2000.00"), pnh.revenue().add(rep.revenue()));
        assertEquals(new BigDecimal("1000.00"), pnh.revenue());
    }
}
