package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.SaleTransaction;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;

/** Fix 2: no lock of our own, thread-safe building blocks instead. */
public final class AtomicRunningTotals implements RunningTotals {
    private final LongAdder rows = new LongAdder();
    private final AtomicReference<BigDecimal> revenue =
            new AtomicReference<>(BigDecimal.ZERO);
    private final ConcurrentHashMap<String, BigDecimal> byCategory =
            new ConcurrentHashMap<>();

    @Override
    public void add(SaleTransaction t) {
        BigDecimal r = t.revenue();
        rows.increment();
        revenue.accumulateAndGet(r, BigDecimal::add);

        byCategory.merge(t.category(), r, BigDecimal::add);
    }

    @Override
    public long rows() {
        return rows.sum();
    }

    @Override
    public BigDecimal revenue() {
        return revenue.get();
    }

    @Override
    public Map<String, BigDecimal> revenueByCategory() {
        return Map.copyOf(byCategory);
    }
}
