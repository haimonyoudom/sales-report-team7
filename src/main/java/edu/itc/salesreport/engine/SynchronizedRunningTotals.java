package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.SaleTransaction;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Thread-safe totals: every access to the fields holds this object's monitor. */
public final class SynchronizedRunningTotals implements RunningTotals {
    // All three fields are guarded by this object's monitor (this).
    private long rows;
    private BigDecimal revenue = BigDecimal.ZERO;
    private final Map<String, BigDecimal> byCategory = new HashMap<>();

    @Override
    public void add(SaleTransaction t) {
        // Computing this uses only the transaction, not shared state.
        BigDecimal r = t.revenue();
        synchronized (this) {
            rows++;
            revenue = revenue.add(r);
            byCategory.merge(t.category(), r, BigDecimal::add);
        }
    }

    @Override
    public synchronized long rows() {
        return rows;
    }

    @Override
    public synchronized BigDecimal revenue() {
        return revenue;
    }

    @Override
    public synchronized Map<String, BigDecimal> revenueByCategory() {
        return Map.copyOf(byCategory);
    }
}
