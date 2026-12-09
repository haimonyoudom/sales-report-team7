package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.SaleTransaction;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** BROKEN on purpose: correct with one thread, wrong with many. */
public final class UnsafeRunningTotals implements RunningTotals {
    private long rows;
    private BigDecimal revenue = BigDecimal.ZERO;
    private final Map<String, BigDecimal> byCategory = new HashMap<>();

    @Override
    public void add(SaleTransaction t) {
        BigDecimal r = t.revenue();
        // 1. Read-modify-write: another thread can overwrite rows++.
        rows++;
        // 2. BigDecimal is immutable: this assignment is also read-modify-write.
        revenue = revenue.add(r);
        // 3. Check-then-act on a non-thread-safe HashMap can lose updates.
        BigDecimal old = byCategory.getOrDefault(t.category(), BigDecimal.ZERO);
        byCategory.put(t.category(), old.add(r));
    }

    @Override public long rows() { return rows; }
    @Override public BigDecimal revenue() { return revenue; }
    @Override public Map<String, BigDecimal> revenueByCategory() {
        return Map.copyOf(byCategory);
    }
}
