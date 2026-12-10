package edu.itc.salesreport.engine;

import java.math.BigDecimal;

/**
 * Two head-office clerks correct bookings in opposite directions.
 * Usage: DeadlockDemo broken|fixed
 */
public final class DeadlockDemo {
    public static void main(String[] args) throws InterruptedException {
        boolean broken = args.length == 0 || args[0].equals("broken");
        BranchLedger pnh = new BranchLedger("PNH", new BigDecimal("1000.00"));
        BranchLedger rep = new BranchLedger("REP", new BigDecimal("1000.00"));
        BigDecimal amount = new BigDecimal("1.00");

        Thread clerk1 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                if (broken) {
                    RevenueCorrections.moveBroken(pnh, rep, amount);
                } else {
                    RevenueCorrections.move(pnh, rep, amount);
                }
            }
        }, "clerk-PNH-to-REP");

        Thread clerk2 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                if (broken) {
                    RevenueCorrections.moveBroken(rep, pnh, amount);
                } else {
                    RevenueCorrections.move(rep, pnh, amount);
                }
            }
        }, "clerk-REP-to-PNH");

        System.out.println("pid " + ProcessHandle.current().pid() + ", mode " + (broken ? "broken" : "fixed"));
        clerk1.start();
        clerk2.start();
        clerk1.join(2_000); // wait at most 2 s each
        clerk2.join(2_000);
        if (clerk1.isAlive() || clerk2.isAlive()) {
            System.out.println("clerks still running: deadlock?");
            System.out.println("run: jcmd " + ProcessHandle.current().pid() + " Thread.print (then press Ctrl+C here)");
            clerk1.join(); // waits forever
        }
        System.out.println("done: PNH " + pnh.revenue() + ", REP " + rep.revenue()
                + ", sum " + pnh.revenue().add(rep.revenue()));
    }
}
