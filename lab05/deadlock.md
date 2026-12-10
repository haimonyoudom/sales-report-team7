# Lab 05 — Deadlock Analysis

## Thread Dump Excerpt (`lab05/deadlock-dump.txt`)

```text
Found one Java-level deadlock:
=============================
"clerk-PNH-to-REP":
  waiting to lock monitor 0x000001f7ae78dfa0 (object 0x00000007157488b0, a edu.itc.salesreport.engine.BranchLedger),
  which is held by "clerk-REP-to-PNH"

"clerk-REP-to-PNH":
  waiting to lock monitor 0x000001f7ae78d6b0 (object 0x00000007158215d8, a edu.itc.salesreport.engine.BranchLedger),
  which is held by "clerk-PNH-to-REP"

Java stack information for the threads listed above:
===================================================
"clerk-PNH-to-REP":
	at edu.itc.salesreport.engine.RevenueCorrections.moveBroken(RevenueCorrections.java:14)
	- waiting to lock <0x00000007157488b0> (a edu.itc.salesreport.engine.BranchLedger)
	- locked <0x00000007158215d8> (a edu.itc.salesreport.engine.BranchLedger)
	at edu.itc.salesreport.engine.DeadlockDemo.lambda$main$0(DeadlockDemo.java:19)
	at edu.itc.salesreport.engine.DeadlockDemo$$Lambda/0x000000008a040428.run(Unknown Source)
	at java.lang.Thread.runWith(java.base@25.0.2/Thread.java:1487)
	at java.lang.Thread.run(java.base@25.0.2/Thread.java:1474)
"clerk-REP-to-PNH":
	at edu.itc.salesreport.engine.RevenueCorrections.moveBroken(RevenueCorrections.java:14)
	- waiting to lock <0x00000007158215d8> (a edu.itc.salesreport.engine.BranchLedger)
	- locked <0x00000007157488b0> (a edu.itc.salesreport.engine.BranchLedger)
	at edu.itc.salesreport.engine.DeadlockDemo.lambda$main$1(DeadlockDemo.java:29)
	at edu.itc.salesreport.engine.DeadlockDemo$$Lambda/0x000000008a041800.run(Unknown Source)
	at java.lang.Thread.runWith(java.base@25.0.2/Thread.java:1487)
	at java.lang.Thread.run(java.base@25.0.2/Thread.java:1474)

Found 1 deadlock.
```

## Clerk Thread Summary

| Thread | State | Lock Held | Lock Waited For | Source Line |
|--------|-------|-----------|-----------------|-------------|
| `clerk-PNH-to-REP` | `BLOCKED (on object monitor)` | `<0x00000007158215d8>` (`edu.itc.salesreport.engine.BranchLedger`, `PNH`) | `<0x00000007157488b0>` (`edu.itc.salesreport.engine.BranchLedger`, `REP`, held by `clerk-REP-to-PNH`) | `RevenueCorrections.java:14` (called from `DeadlockDemo.java:19`) |
| `clerk-REP-to-PNH` | `BLOCKED (on object monitor)` | `<0x00000007157488b0>` (`edu.itc.salesreport.engine.BranchLedger`, `REP`) | `<0x00000007158215d8>` (`edu.itc.salesreport.engine.BranchLedger`, `PNH`, held by `clerk-PNH-to-REP`) | `RevenueCorrections.java:14` (called from `DeadlockDemo.java:29`) |
