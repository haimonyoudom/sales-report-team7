# Task 4 — SharedTotalsReportEngine

## Proving the stress test can fail (without `synchronized` on `SharedBranchTotals.add`)

Removing `synchronized` from `SharedBranchTotals.add(SaleTransaction)` caused `SharedTotalsReportEngineTest` to fail immediately on run 1 because concurrent tasks lost updates to the shared `BranchAccumulator` (every branch reported lower revenue, discounts, and receipt counts than the sequential baseline):

```text
[ERROR] Tests run: 2, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 0.942 s <<< FAILURE! -- in edu.itc.salesreport.engine.SharedTotalsReportEngineTest
[ERROR] edu.itc.salesreport.engine.SharedTotalsReportEngineTest.fiftyRunsEqualTheSequentialReport -- Time elapsed: 0.169 s <<< FAILURE!
org.opentest4j.AssertionFailedError: branches, run 1 ==> expected: <[BranchSummary[branch=BTB, revenue=97786.72, discounts=988.48, receipts=3028, ...
but was: <[BranchSummary[branch=BTB, revenue=84591.87, discounts=895.64, receipts=2904, ...
```

Restoring `synchronized` on `add()` makes all 50 runs match `SequentialReportEngine` with `0` failures and `peakOpenFiles() <= 4`.

## Timing comparison (`EngineTiming 2000 8`)

- **CPU:** AMD Ryzen 9 5900HX with Radeon Graphics
- **Logical cores:** 16 (`Runtime.getRuntime().availableProcessors()`)
- **Dataset:** 180,000 rows (`rowsPerFile = 2000`, 90 files), 8 worker threads, 1 warm-up run + 5 measured runs per engine

| Engine | Median (ms) | All runs (ms) | Matches sequential? |
| --- | ---: | --- | --- |
| `SequentialReportEngine` | 173 | `[170, 173, 173, 184, 198]` | `true` |
| `PoolReportEngine` | 75 | `[72, 73, 75, 75, 81]` | `true` |
| `SharedTotalsReportEngine` | 101 | `[95, 101, 101, 103, 112]` | `true` |

- **Peak open files (`SharedTotalsReportEngine`):** `4` (bounded by `Semaphore(4)`).

## Sharing vs. not sharing

`PoolReportEngine` is faster (75 ms vs. 101 ms) because each worker thread parses and accumulates its file into its own private `BranchAccumulator` with zero locking or lock contention, and only merges the 90 partial accumulators once on the main thread at the end. In `SharedTotalsReportEngine`, 8 worker threads repeatedly contend for the same three `SharedBranchTotals` monitor locks on every single row (180,000 lock acquisitions) and are also throttled to 4 concurrent file reads by the `Semaphore(4)`. You would still choose a shared, locked total when you need live/streaming progress totals visible while work is still running (such as a real-time dashboard or running counters), or when keeping one private accumulator per task would use too much memory (for example, when each accumulator holds huge distinct key sets or large state across thousands of tasks).
