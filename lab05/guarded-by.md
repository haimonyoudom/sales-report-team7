# Lab 05 — Shared Mutable State and Guards

Every shared changing field in Lab 05 and the synchronization mechanism (guard) that protects it:

| Class | Field | Guard | Why |
| --- | --- | --- | --- |
| `UnsafeRunningTotals` | `rows`, `revenue`, `byCategory` | None (unguarded) | Intentionally unsafe baseline for Task 1 to demonstrate lost updates |
| `SynchronizedRunningTotals` | `rows`, `revenue`, `byCategory` | Lock of `this` | All three fields change together in `add()` and are read consistently in synchronized getters |
| `AtomicRunningTotals` | `rows` | `LongAdder` (atomic) | A counter updated concurrently by every row |
| `AtomicRunningTotals` | `revenue` | `AtomicReference<BigDecimal>` (atomic) | Updated concurrently via `accumulateAndGet` without holding a monitor lock |
| `AtomicRunningTotals` | `byCategory` | `ConcurrentHashMap<String, BigDecimal>` | Per-key read-add-write updates are performed atomically via `merge()` |
| `SharedBranchTotals` | `acc` | Lock of `this` | `BranchAccumulator` is not thread-safe; `add()` and `copy()` synchronize on `this` |
| `SharedTotalsReportEngine` | `openFiles` | `Semaphore` | Limits the number of simultaneously open files to `maxOpenFiles` |
| `SharedTotalsReportEngine` | `open` | `AtomicInteger` | Tracks the current count of open files across worker threads |
| `SharedTotalsReportEngine` | `peakOpen` | `AtomicInteger` | Records the maximum concurrent open files atomically via `accumulateAndGet(..., Math::max)` |
| `SharedTotalsReportEngine` | `branches` | `ConcurrentHashMap<String, SharedBranchTotals>` | Atomically creates one `SharedBranchTotals` per branch via `computeIfAbsent()` |
| `SharedTotalsReportEngine` | `invalidRows` | `ConcurrentLinkedQueue<String>` | Lock-free thread-safe queue collecting invalid-row messages from worker threads |
| `SharedTotalsReportEngine` | `done` (local in `generate`) | `CountDownLatch` | Coordinates completion of all submitted file tasks before the main thread assembles the report |
| `BranchLedger` | `revenue` | Lock of `this` (+ global ascending `branch()` lock order in `RevenueCorrections.move`) | `synchronized` methods guard single-ledger reads/updates; acquiring two ledger locks in ascending `branch()` order prevents deadlock |
| `BoundedBuffer` | `items` | Lock of `this` | `ArrayDeque` is not thread-safe; `put()` and `take()` synchronize on `this` and coordinate via `wait()`/`notifyAll()` |
| `ConditionBuffer` | `items` | `lock` (`ReentrantLock`) with `notFull`/`notEmpty` `Condition`s | All mutations and size checks on `ArrayDeque` happen inside `lock.lockInterruptibly()` / `finally { lock.unlock(); }` |
| `ProducerConsumerReportEngine` | `buffer` (local in `generate`) | Internal monitor lock of `BoundedBuffer` | Shared between producer and consumer threads to hand off `FileChunk`s and poison pills safely |
