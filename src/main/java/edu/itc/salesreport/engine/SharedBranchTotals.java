package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.SaleTransaction;

/**
 * Thread-safe wrapper around the (not thread-safe) BranchAccumulator.
 * Guard: every access to "acc" holds the lock of "this".
 */
public final class SharedBranchTotals {
    private final BranchAccumulator acc = new BranchAccumulator();

    public synchronized void add(SaleTransaction t) {
        acc.add(t);
    }

    /** A private copy: the caller may use it without the lock. */
    public synchronized BranchAccumulator copy() {
        return new BranchAccumulator().merge(acc);
    }
}
