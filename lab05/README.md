# Lab 05 — Thread Communication and Synchronization

## Lab 05 Files

| Path | Task | Purpose |
| --- | --- | --- |
| `src/main/java/edu/itc/salesreport/engine/MonthFiles.java` | Setup | Helper for listing and reading monthly branch CSV files |
| `src/main/java/edu/itc/salesreport/engine/RunningTotals.java` | Task 1 | Interface for aggregating row counts, total revenue, and per-category revenue |
| `src/main/java/edu/itc/salesreport/engine/UnsafeRunningTotals.java` | Task 1 | Intentionally unsynchronized `RunningTotals` implementation to expose lost updates |
| `src/main/java/edu/itc/salesreport/engine/LostUpdateExperiment.java` | Task 1–3 | CLI experiment demonstrating lost updates vs. synchronized and atomic fixes |
| `lab05/lost-update.md` | Task 1 | Recorded lost-update experiment measurements and analysis |
| `src/main/java/edu/itc/salesreport/engine/SynchronizedRunningTotals.java` | Task 2 | Thread-safe `RunningTotals` guarded by `this` monitor lock |
| `src/test/java/edu/itc/salesreport/engine/RunningTotalsTest.java` | Task 2–3 | 50-run concurrent stress tests for `SynchronizedRunningTotals` and `AtomicRunningTotals` |
| `lab05/fixes.md` | Task 2–3 | Explanations of monitor locks, `volatile`, `ConcurrentHashMap.merge`, and `TotalsTiming` benchmarks |
| `lab05/validation.md` | Task 1–2 | Initial local validation notes from the starter kit |
| `src/main/java/edu/itc/salesreport/engine/AtomicRunningTotals.java` | Task 3 | Lock-free `RunningTotals` using `LongAdder`, `AtomicReference`, and `ConcurrentHashMap` |
| `src/main/java/edu/itc/salesreport/engine/TotalsTiming.java` | Task 3 | Timing harness comparing `SynchronizedRunningTotals` and `AtomicRunningTotals` across thread counts |
| `src/main/java/edu/itc/salesreport/engine/SharedBranchTotals.java` | Task 4 | Thread-safe wrapper around `BranchAccumulator` guarded by `this` |
| `src/main/java/edu/itc/salesreport/engine/SharedTotalsReportEngine.java` | Task 4 | Concurrent report engine using `ExecutorService`, `CountDownLatch`, `Semaphore`, and `SharedBranchTotals` |
| `src/main/java/edu/itc/salesreport/engine/EngineTiming.java` | Task 4 | Timing comparison between sequential, pool, and shared-totals report engines |
| `src/test/java/edu/itc/salesreport/engine/SharedTotalsReportEngineTest.java` | Task 4 | Stress test verifying `SharedTotalsReportEngine` correctness and open-file `Semaphore` bound |
| `lab05/engine.md` | Task 4 | Measurements and design notes for `SharedTotalsReportEngine` |
| `src/main/java/edu/itc/salesreport/engine/BranchLedger.java` | Task 5 | Thread-safe per-branch revenue ledger guarded by `this` |
| `src/main/java/edu/itc/salesreport/engine/RevenueCorrections.java` | Task 5 | Cross-branch revenue transfers (`moveBroken` and deadlock-free `move` via global lock order) |
| `src/main/java/edu/itc/salesreport/engine/DeadlockDemo.java` | Task 5 | Demo reproducing a two-thread deadlock in `broken` mode and verifying the fix in `fixed` mode |
| `src/test/java/edu/itc/salesreport/engine/RevenueCorrectionsTest.java` | Task 5 | Preemptive-timeout concurrency test verifying opposite moves finish with preserved total sum |
| `lab05/deadlock-dump.txt` | Task 5 | `jcmd <pid> Thread.print` output capturing the Java-level deadlock |
| `lab05/deadlock.md` | Task 5 | Deadlock dump excerpt and per-thread lock/state/source-line analysis |
| `lab05/guarded-by.md` | Task 5 | Inventory of every shared mutable field in Lab 05 and its synchronization guard |
| `lab05/README.md` | Task 5 | Lab 05 file index, reused earlier-lab inputs, and change log |
| `src/main/java/edu/itc/salesreport/engine/BoundedBuffer.java` | Challenge | Bounded blocking queue built with `synchronized`, `wait()`, and `notifyAll()` |
| `src/main/java/edu/itc/salesreport/engine/ConditionBuffer.java` | Challenge | Bounded blocking queue built with `ReentrantLock` and two `Condition`s (`notFull`, `notEmpty`) |
| `src/main/java/edu/itc/salesreport/engine/ProducerConsumerReportEngine.java` | Challenge | Producer-consumer `ReportEngine` using `BoundedBuffer` and poison pills |
| `src/main/java/edu/itc/salesreport/engine/BufferTiming.java` | Challenge | Timing harness (1 warm-up, 5 runs, median) comparing `ArrayBlockingQueue`, `BoundedBuffer`, and `ConditionBuffer` |
| `src/test/java/edu/itc/salesreport/engine/BoundedBufferTest.java` | Challenge | 10-run concurrent stress test for `BoundedBuffer` (4 producers, 4 consumers) |
| `src/test/java/edu/itc/salesreport/engine/ConditionBufferTest.java` | Challenge | 10-run concurrent stress test for `ConditionBuffer` (4 producers, 4 consumers) |
| `src/test/java/edu/itc/salesreport/engine/ProducerConsumerReportEngineTest.java` | Challenge | Verifies `ProducerConsumerReportEngine` equals `SequentialReportEngine` across 20 runs |
| `lab05/challenge.md` | Challenge | Answers to the three synchronization questions and `BufferTiming` speed comparison |

## Earlier-Lab Inputs Reused

- **Git tag `lab-03-task5` / `main` baseline (`07585ea` + fallback kit for Task 4 engine classes):**
  - `edu.itc.salesreport.ingest.CsvTransactionParser`, `TransactionParser`, `InvalidRowException`, `SalesDataGenerator`
  - `edu.itc.salesreport.model.SaleTransaction`, `MonthlyReport`
  - `edu.itc.salesreport.engine.BranchAccumulator`, `ReportAssembler`, `ReportEngine`, `SequentialReportEngine`, `PoolReportEngine` (from Task 4 fallback/baseline engine refactoring)

## Change Log

| Date | Who | What |
| --- | --- | --- |
| 2026-12-10 | caro | Completed Lab 05 Task 5: reproduced deadlock with `DeadlockDemo broken` and `jcmd`, documented dump in `deadlock.md`, fixed `RevenueCorrections.move` with global `branch()` lock order, added `RevenueCorrectionsTest`, documented all guards in `guarded-by.md`, and updated `lab05/README.md`. |
| 2026-12-10 | team7 | Completed Lab 05 Challenge: implemented `BoundedBuffer` (`wait`/`notifyAll`), `ConditionBuffer` (`ReentrantLock` + two `Condition`s), `ProducerConsumerReportEngine` using `BoundedBuffer` with poison pills, added stress/equivalence tests and `BufferTiming`, wrote `lab05/challenge.md`, and updated `lab05/guarded-by.md` and `lab05/README.md`. |
