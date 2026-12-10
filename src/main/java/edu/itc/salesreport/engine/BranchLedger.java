package edu.itc.salesreport.engine;

import java.math.BigDecimal;

/** Revenue booked for one branch. Guard: the lock of "this". */
public final class BranchLedger {
    private final String branch;
    private BigDecimal revenue;

    public BranchLedger(String branch, BigDecimal revenue) {
        this.branch = branch;
        this.revenue = revenue;
    }

    public String branch() {
        return branch;
    }

    public synchronized BigDecimal revenue() {
        return revenue;
    }

    public synchronized void add(BigDecimal amount) {
        revenue = revenue.add(amount);
    }
}
