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
