# Lab 05 — Challenge: Your Own Blocking Queue

## Implementation Summary

- **`BoundedBuffer<T>`** (`src/main/java/edu/itc/salesreport/engine/BoundedBuffer.java`): Bounded blocking queue implemented with `synchronized`, `wait()`, and `notifyAll()`, guarding an `ArrayDeque<T>` with the monitor lock of `this`.
- **`ConditionBuffer<T>`** (`src/main/java/edu/itc/salesreport/engine/ConditionBuffer.java`): Bounded blocking queue implemented with `ReentrantLock` and two separate `Condition`s (`notFull` and `notEmpty`), with `lock.unlock()` always inside a `finally` block.
- **`ProducerConsumerReportEngine`** (`src/main/java/edu/itc/salesreport/engine/ProducerConsumerReportEngine.java`): Producer-consumer `ReportEngine` backed by `BoundedBuffer<FileChunk>` and one poison pill per consumer.
- **Tests**:
  - `BoundedBufferTest`: 10/10 runs pass (4 producers × 25,000 items, 4 consumers, capacity 16, 20 s timeout).
  - `ConditionBufferTest`: 10/10 runs pass on the identical workload.
  - `ProducerConsumerReportEngineTest`: 20/20 runs match `SequentialReportEngine` on `branches()`, `chain()`, and sorted `anomalies()`.

---

## Questions

### 1. Why `while` and not `if` around `wait()` / `await()`?

Two reasons make re-checking the condition in a `while` loop mandatory:

1. **Another thread can steal the condition before the awakened thread reacquires the lock.** When a producer calls `notifyAll()` (or `notEmpty.signal()`), a waiting consumer becomes runnable, but it must still reacquire the lock before returning from `wait()` / `await()`. Between the signal and lock acquisition, a different consumer that was already running can grab the lock first and remove the last item. If the awakened thread used `if`, it would skip re-checking `items.isEmpty()` and call `removeFirst()` on an empty deque (throwing `NoSuchElementException`) — or symmetrically, a producer would exceed `capacity`.
2. **Spurious wakeups.** Both `Object.wait()` and `Condition.await()` are permitted by the JVM and OS threading primitives to return without a matching `notify`/`signal` or interrupt. A `while` loop guarantees that the invariant (`items.size() < capacity` before `addLast`, `!items.isEmpty()` before `removeFirst`) actually holds when the thread proceeds.

### 2. Why `notifyAll()` and not `notify()` in `BoundedBuffer`?

An intrinsic monitor (`synchronized` on `this`) has only **one wait set**, so waiting producers (blocked because the buffer is full) and waiting consumers (blocked because the buffer is empty) share the exact same queue of waiting threads.

If `put()` or `take()` used `notify()`, the JVM picks one arbitrary thread from that single wait set — and it can pick a thread of the **same kind**:

- Suppose capacity is 1, the buffer is empty, Consumer C1 and Consumer C2 are both waiting in `take()`, and Producer P1 puts 1 item and calls `notify()`, waking C1.
- Suppose before C1 finishes, Producer P2 also enters `put()` while the buffer is full and waits. Now C1 takes the item and calls `notify()` — if the JVM wakes **C2** instead of **P2**, C2 sees the buffer is still empty and goes right back to `wait()`. Meanwhile **P2** is never woken up. Every thread is now waiting forever (lost wakeup / deadlock).

Calling `notifyAll()` wakes every waiting thread so at least one thread of the opposite kind is guaranteed to wake up, re-check its `while` condition, and make progress.

### 3. Why is `signal()` enough in `ConditionBuffer`?

`ConditionBuffer` uses a `ReentrantLock` with **two separate condition queues**:

- Producers only wait on `notFull` (`while (items.size() == capacity) notFull.await()`).
- Consumers only wait on `notEmpty` (`while (items.isEmpty()) notEmpty.await()`).

Because the two wait sets are strictly segregated:

- When `put()` adds 1 item, it calls `notEmpty.signal()`, which is **guaranteed** to wake a consumer (if any is waiting) — it can never accidentally wake another producer.
- When `take()` removes 1 item, it calls `notFull.signal()`, which is **guaranteed** to wake a producer (if any is waiting) — it can never accidentally wake another consumer.

Since each `put()` creates space/data for at most one consumer and each `take()` frees one slot for at most one producer, waking a single waiter on the matching `Condition` is both safe against lost wakeups and avoids the unnecessary context-switching ("thundering herd") of waking all waiters.

---

## Speed Comparison (`BufferTiming`)

- **Hardware**: `Intel(R) Core(TM) i9-14900HX (32 logical processors)`, Java 26.0.1
- **Workload**: 4 producers × 50,000 items (200,000 total items), 4 consumers, queue capacity 16
- **Method**: 1 warm-up run followed by 5 measured runs; median reported (`java -cp target/classes edu.itc.salesreport.engine.BufferTiming 50000 16`)

| Queue | Median (ms) | All 5 runs (ms) |
| --- | ---: | --- |
| `ArrayBlockingQueue` | 629 | `[582, 616, 629, 630, 633]` |
| `BoundedBuffer` (`wait`/`notifyAll`) | 619 | `[592, 599, 619, 650, 717]` |
| `ConditionBuffer` (`ReentrantLock` + 2 `Condition`s) | 655 | `[606, 639, 655, 676, 753]` |

**Observation:** All three implementations use a single lock around every `put` and `take`, so with 8 threads contending heavily on a small 16-slot buffer, lock contention dominates total runtime and all three medians land close together (~620–655 ms). `ArrayBlockingQueue` shows the tightest spread across runs (`582–633 ms`) thanks to its fixed-array ring buffer and `ReentrantLock` + two-`Condition` implementation inside `java.util.concurrent`, while `BoundedBuffer` and `ConditionBuffer` show slightly wider variance (`592–717 ms` and `606–753 ms`) under contention.
