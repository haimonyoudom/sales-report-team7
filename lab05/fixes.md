# Task 2 — Fix it with synchronized

## Why the lock must be the same

`add()` protects all three shared fields with `synchronized (this)`. The three getters are synchronized methods, which also acquire this object's monitor. If a reader or writer used a different lock, the operations would not exclude one another and the fields would not have a consistent happens-before relationship.

## Experiment 1 — Wrong lock

Replacing `synchronized (this)` with `synchronized (new Object())` does not protect the shared totals. Each call creates a different lock object, so two threads do not block one another; the updates still race. The lecturer's reference run reported 20 wrong runs out of 20 (lowest rows: 2,028 of 4,500).

## Experiment 2 — volatile

`volatile` provides visibility and ordering for individual reads and writes, but it does not make compound read-modify-write operations such as `rows++` or `revenue = revenue.add(r)` atomic, so updates can still be lost. The lecturer's reference run reported 20 wrong runs out of 20 (lowest rows: 1,890 of 4,500).

The temporary `VolatileRunningTotals` class is intentionally not included in the final project; create it only for the experiment, then delete it as instructed.

## Why is `t.revenue()` computed before the synchronized block?

`t.revenue()` uses only the transaction's own fields and does not access shared state, so it can be calculated outside the critical section. This keeps the lock held for less time and allows other threads to update the totals sooner.


# Task 3 — Fix it with atomics and ConcurrentHashMap.merge

## Why `getOrDefault` + `put` on a `ConcurrentHashMap` still loses updates

With `LongAdder` for `rows` and `AtomicReference.accumulateAndGet` for `revenue`, running `LostUpdateExperiment atomic 20 8 50` gave the right row count and total revenue (`rows=4500`, `revenue=47043.42`), yet still failed 20 out of 20 runs because the per-category totals were too low:

```text
rows=4500 revenue=47043.42
byCategory={Beverages=4239.38, Electronics=14401.59, Grocery=8743.51, Household=5321.03, Personal Care=9820.98, Stationery=3491.42}
expected  ={Beverages=4318.67, Electronics=14656.23, Grocery=9010.30, Household=5449.62, Personal Care=10020.18, Stationery=3588.42}
```

A `ConcurrentHashMap` guarantees that each individual `getOrDefault` or `put` call is thread-safe, not that a sequence of two calls is atomic. Two threads updating the same category can both call `getOrDefault` and read the same `old` value, each add their own transaction revenue locally, and then both call `put`. The second `put` overwrites the first thread's update, causing a lost update in `byCategory`.

Replacing the two calls with `byCategory.merge(t.category(), r, BigDecimal::add)` performs the read-add-write for that key atomically inside the map. Re-running `LostUpdateExperiment atomic 20 8 50` then produces `0 wrong, 0 hangs, lowest rows 4500 of 4500`.

## Timing comparison (`TotalsTiming 2000`)

- **CPU:** AMD Ryzen 9 5900HX with Radeon Graphics
- **Logical cores:** 16 (`Runtime.getRuntime().availableProcessors()`)
- **Dataset:** 179,977 rows (`rowsPerFile = 2000`), 1 warm-up run + 5 measured runs per configuration

| impl | threads | median ms | all runs (ms) |
| --- | ---: | ---: | --- |
| sync | 1 | 17 | `[16, 17, 17, 19, 25]` |
| sync | 2 | 26 | `[25, 25, 26, 26, 27]` |
| sync | 4 | 27 | `[25, 26, 27, 27, 29]` |
| sync | 8 | 25 | `[25, 25, 25, 26, 35]` |
| atomic | 1 | 15 | `[14, 15, 15, 21, 23]` |
| atomic | 2 | 22 | `[20, 21, 22, 22, 23]` |
| atomic | 4 | 22 | `[21, 22, 22, 23, 25]` |
| atomic | 8 | 30 | `[26, 28, 30, 30, 31]` |

### Do more threads make these totals faster? Why or why not?

No — 1 thread is the fastest for both implementations (17 ms for `sync`, 15 ms for `atomic`), and adding more threads makes both slower (25–27 ms for `sync`, rising to 30 ms for `atomic` at 8 threads). The work per row is tiny (a few additions) and every thread updates the exact same shared variables (`revenue` and the 6 category keys), which creates heavy **contention**. In `SynchronizedRunningTotals`, threads queue up waiting to acquire the single monitor lock and bounce the cache line between cores. In `AtomicRunningTotals`, there is no explicit lock, but `revenue.accumulateAndGet(...)` still suffers severe compare-and-swap (CAS) **contention** on the single `AtomicReference` (retrying whenever another thread wins the CAS), and `byCategory.merge(...)` contends on the few category buckets. Because coordination overhead dominates the tiny amount of per-row arithmetic, parallelism hurts throughput here instead of helping.
