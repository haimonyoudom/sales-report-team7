# Lab-06 · Concept of Multitasking

| File | Task | Content |
| --- | --- | --- |
| `observations.md` | 1 | Process vs. thread counts (`ThreadMXBean`, `jcmd`, OS threads), CPU time, and answers |
| `thread-dump.txt` | 1 | `jcmd Thread.print` dump for `PoolReportEngine` |
| `thread-dump-virtual.txt` | 1 | `jcmd Thread.print` dump for virtual-thread `ExecutorReportEngine` |
| `io-raw.txt` | 2 | Raw benchmark output from `IoBenchmark` (two full sets) |
| `io-results.md` | 2 | Waiting-work results (platform pools vs. virtual threads), throughput chart, Little's law arithmetic, answers |
| `cpu-results.md` | 3 | Computing-work results (`CpuBenchmark` across pool sizes and virtual threads), speed-up chart, pool-sizing decision |
| `process-run.md` | 4 | `WorkerMain` exit codes, `ProcessReportEngine` run, `WORKER_FAIL` crash drill, `WORKER_HANG` timeout drill, `mvn verify` output |
| `comparison.md` | 5 | Four-model comparison (`sequential`, `pool-16`, `virtual`, `process`) on `data-big`, crash-in-one-branch row, explanation of surprising numbers |
| `adr-006-multitasking-model.md` | 5 | Architecture Decision Record assigning a multitasking model to each of the 5 system parts with cited evidence and diagram |
| `README.md` | 5 | Lab-06 index of files, reused inputs, and change log |
| `backpressure.md` | Challenge | Bounded (`Flow`) vs. unbounded ingestion benchmarks, `-Xmx48m`/`-Xmx24m` heap tests, `BATCH`/buffer experiments, and why dropping rows is wrong |

## Inputs reused

| Input | From | Commit or tag |
| --- | --- | --- |
| `ReportEngine`, `SequentialReportEngine`, `PoolReportEngine`, `ExecutorReportEngine`, `CpuMeter`, `ReportCheck`, `Stats`, `SalesDataGenerator`, `MonthlyReport` | Lab-04 / Lab-06 starter kit | `361d364` |
| `ReportViewModel` (report viewer UI design referenced in ADR-006) | Lab-03 | `lab-03-task5` (`9eb6e82`) |
| Thread-safety and concurrency patterns (shared totals, deadlock prevention) | Lab-05 | `d883bcb` / `8dc5945` |

## Change log

| Date | Author(s) | Change |
| --- | --- | --- |
| 2026-12-24 | haimonyoudom | Set up Lab-06 (`361d364`), Task 1 `ObserveRun` & thread dumps (`e75e0cd`), Task 2 `IoBenchmark` waiting-work results (`2e3b185`) |
| 2026-12-24 | caro | Task 3 `CpuBenchmark` & CPU-bound pool sizing (`4ead36a`, `8521069`), Task 4 `SummaryLine`, `WorkerMain`, `ProcessReportEngine`, tests, and crash/hang drills (`c1293c9`, `bdd724b`, `3a93ad0`) |
| 2026-12-29 | caro, haimonyoudom | Task 5 `ModelComparison`, `comparison.md`, `adr-006-multitasking-model.md`, and `lab06/README.md` |
| 2026-12-29 | THENG VAN HENG | Lab-06 Challenge: implemented `FlowIngestion` (`request(n)` back-pressure), added `FlowIngestionTest`, ran heap/`BATCH`/buffer experiments, wrote `backpressure.md`, and updated `lab06/README.md` |
