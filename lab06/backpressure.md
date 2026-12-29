# Lab-06 Challenge · Back-pressure with `java.util.concurrent.Flow`

## Environment & Dataset

- **Dataset:** `data/2026-09` generated with `SalesDataGenerator 2026-09 5000 data` (90 files across 3 branches × 30 days, **449,905 valid rows**, exact sequential revenue **`4072992.59`**).
- **Hardware:** `Intel(R) Core(TM) i9-14900HX` (32 logical processors), Windows, JDK 26.0.1 (compiling with `--release 25`).
- **Subscriber (`ParsingSubscriber`):** Asks for rows strictly via `subscription.request(batch)` — once in `onSubscribe` and again in `onNext` after flushing each batch (`BranchTotals.fromRows(rows)` + 1 ms `slowSave()`).

---

## 1. Bounded (`Flow`) vs. Unbounded (`ConcurrentLinkedQueue`)

| Mode | Heap Limit | Publisher Buffer | `BATCH` | Rows | Revenue | Max Buffered | Wall (ms) | Peak Heap (MB) | Outcome |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `flow` | default | 256 | 256 | 449,905 | `4072992.59` | **288** | 5,399 | 173 | OK |
| `unbounded` | default | — | 256 | 449,905 | `4072992.59` | **98,584** | 5,123 | 246 | OK |
| `flow` | `-Xmx48m` | 256 | 256 | 449,905 | `4072992.59` | **288** | 4,713 | 36 | OK |
| `unbounded` | `-Xmx48m` | — | 256 | 449,905 | `4072992.59` | **120,488** | 4,890 | 67 | OK (heavy GC pressure)* |
| `flow` | `-Xmx24m` | 256 | 256 | 449,905 | `4072992.59` | **288** | 4,752 | 35 | **OK (`exit=0`)** |
| `unbounded` | `-Xmx24m` | — | 256 | — | — | — | — | — | **`OutOfMemoryError` (`exit=1`)** |

*\*Note:* `peakHeapMb()` sums `getPeakUsage().getUsed()` across all heap memory pools (Eden + Survivor + Old Gen), so the reported sum can slightly exceed `-Xmx`. At `-Xmx48m`, the unbounded run barely avoided OOM on this machine thanks to aggressive GC of older strings (still buffering **120,488 rows** vs. **288** with `Flow`), whereas under a tighter **`-Xmx24m`** limit `unbounded` crashed with `java.lang.OutOfMemoryError: Java heap space` while `flow` finished cleanly with the exact revenue (`4072992.59`) and the same 288-row cap.

### Key Observation

Both modes take roughly **4.7–5.4 seconds** at `BATCH=256` because the slow parser (`1 ms` per batch) sets the pace. Back-pressure does **not** slow down end-to-end throughput; it stops the fast file reader from flooding RAM (`max buffered = 288` with `Flow` vs. `98,584–120,488` without it).

---

## 2. `BATCH` Size and Publisher Buffer Experiments

All runs below use `flow` mode on the same `data/2026-09` dataset (default heap).

| Experiment | Publisher Buffer | `BATCH` | Rows | Revenue | Max Buffered | Wall (ms) | Peak Heap (MB) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Small batch | 256 | **16** | 449,905 | `4072992.59` | 272 | 60,524 | 34 |
| Baseline | 256 | **256** | 449,905 | `4072992.59` | 288 | 5,399 | 173 |
| Large batch | 256 | **1024** | 449,905 | `4072992.59` | 288 | 2,227 | 173 |
| Small buffer | **32** | 256 | 449,905 | `4072992.59` | 36 | 4,668 | 173 |
| Large buffer | **1024** | 256 | 449,905 | `4072992.59` | 1,152 | 4,291 | 173 |

### Takeaways

- **Effect of `BATCH`:** Because `slowSave()` sleeps `1 ms` per batch regardless of size, `BATCH=16` triggers ~28,120 sleeps (**60.5 s**), while `BATCH=1024` triggers only ~440 sleeps (**2.2 s**). `max buffered` stays bounded by the publisher buffer (`≤ 288` for `buffer=256`).
- **Effect of publisher buffer size:** `SubmissionPublisher` tracks an estimate slightly above the configured buffer (`buffer + ~12.5%` headroom for concurrent handoff): `36` for `buffer=32`, `288` for `buffer=256`, and `1,152` for `buffer=1024`. Smaller buffers tighten peak in-flight memory while barely changing total wall time (`4.3–4.7 s`).

---

## 3. Why Dropping Rows When the Buffer Is Full Would Be Wrong for a Sales Report

Dropping rows on overflow (lossy back-pressure, such as `SubmissionPublisher.offer` with drop semantics) is appropriate for real-time telemetry, metrics, or live video frames where stale samples lose value and approximate aggregates are acceptable. It is **completely wrong for a financial sales report**: every dropped row silently deletes real transactions, corrupts branch and chain revenue totals, breaks receipt counts and product top-10 rankings, and makes the report fail reconciliation against the POS ledger and audit trail. Even worse, dropped rows produce no crash and no obvious error message, so the corrupted report would look valid while being quietly inaccurate. Blocking back-pressure (`submit` + `request(n)`) slows the reader to the parser's pace so memory stays strictly bounded **without losing a single transaction**.

---

## Verification

- `FlowIngestionTest` passes via `mvn -q verify` (`expected.chain().revenue() == r.totals().revenue()`, and `r.maxBuffered() <= 32 + 8`).
- Both `flow` and `unbounded` produce the exact same row count (`449,905`) and revenue (`4072992.59`) on `data/2026-09`.
