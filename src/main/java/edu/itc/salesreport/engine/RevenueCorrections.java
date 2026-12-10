package edu.itc.salesreport.engine;

import java.math.BigDecimal;

/**
 * Head office moves revenue that was booked at the wrong branch.
 * Both ledgers must change together, so we hold both locks.
 */
public final class RevenueCorrections {
    /** BROKEN: locks "from" first. Two opposite moves can deadlock. */
    public static void moveBroken(BranchLedger from, BranchLedger to, BigDecimal amount) {
        synchronized (from) {
            synchronized (to) {
                from.add(amount.negate());
                to.add(amount);
            }
        }
    }

    /** FIXED: always lock the branch with the smaller code first. */
    public static void move(BranchLedger from, BranchLedger to, BigDecimal amount) {
        BranchLedger first = from.branch().compareTo(to.branch()) <= 0 ? from : to;
        BranchLedger second = first == from ? to : from;
        synchronized (first) {
            synchronized (second) {
                from.add(amount.negate());
                to.add(amount);
            }
        }
    }
}
