package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.SaleTransaction;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Live totals for the whole chain, updated by many worker threads.
 * add() is called from many threads; getters are called after workers finish.
 */
public interface RunningTotals {
    void add(SaleTransaction t);
    long rows();
    BigDecimal revenue();
    Map<String, BigDecimal> revenueByCategory();
}
