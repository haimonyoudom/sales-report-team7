# Task 5: Four Multitasking Models Comparison

## Method

`ModelComparison` runs the full monthly report for `2026-09` on `data-big` (90 day files, ~1.8 million rows) across four `ReportEngine` implementations in one JVM process:

1. `sequential` (`SequentialReportEngine`)
2. `pool-16` (`PoolReportEngine(16)`, sized to `Runtime.getRuntime().availableProcessors()`)
3. `virtual` (`ExecutorReportEngine(Executors::newVirtualThreadPerTaskExecutor)`)
4. `process` (`ProcessReportEngine`, spawning 3 child worker JVMs—one per branch)

Each model runs **1 warm-up run** followed by **5 measured runs**, reporting the median wall-clock time (`Stats.median`), speed-up relative to `sequential`, average parent-process CPU utilisation (`CpuMeter`), and peak JVM thread count (`ThreadMXBean.getPeakThreadCount()`, reset before each model). Every run is checked against `SequentialReportEngine` via `ReportCheck.requireSameTotals`.

The benchmark was executed twice with worker stderr logs hidden:

```powershell
java -cp target/classes edu.itc.salesreport.ipc.ModelComparison data-big 2>$null
```

## Hardware

- **CPU:** AMD Ryzen 9 5900HX with Radeon Graphics (8 physical cores, 16 logical CPUs)
- **RAM:** 16 GB (15.4 GB usable)
- **OS:** Microsoft Windows 11 Home Single Language
- **JDK:** Oracle JDK 25.0.1 LTS (`build 25.0.1+8-LTS-27`, Java HotSpot 64-Bit Server VM)

## Results

### Run 1

| model | median ms | speed-up | cpu % | peak threads | crash in one branch |
| --- | ---: | ---: | ---: | ---: | --- |
| `sequential` | 2090 | 1.00x | 11.2 | 7 | Shares one JVM: `System.exit(1)` or a native crash kills the whole JVM and aborts all branches; an uncaught exception stops the loop before later branches finish. |
| `pool-16` | 989 | 2.11x | 66.7 | 23 | Shares one JVM: `System.exit(1)` or a native crash kills the whole JVM and every in-flight task, losing all branch results; an uncaught exception in one task fails its `Future` unless caught. |
| `virtual` | 964 | 2.17x | 66.1 | 24 | Shares one JVM: same failure boundary as `pool-16`—`System.exit(1)` or a native crash terminates the entire JVM and all virtual threads immediately. |
| `process` | 2004 | 1.04x | 0.1 | 24 | Isolated per-branch JVM (Task 4 drill, `lab06/process-run.md`): with `WORKER_FAIL=PNH`, `PNH` (`pid 15516`) exited with code `1`, while `REP` (`pid 23652`, revenue `1357597.86`) and `BTB` (`pid 12844`, revenue `1359435.98`) completed with exit `0`; with `WORKER_HANG=REP`, the parent killed `REP` (`pid 12132`) after the 10 s timeout without losing `PNH` or `BTB`. |

### Run 2

| model | median ms | speed-up | cpu % | peak threads | crash in one branch |
| --- | ---: | ---: | ---: | ---: | --- |
| `sequential` | 2097 | 1.00x | 11.1 | 7 | Shares one JVM: `System.exit(1)` or native crash kills the whole process; no other branch results survive. |
| `pool-16` | 900 | 2.33x | 70.5 | 23 | Shares one JVM: `System.exit(1)` or native crash kills the entire JVM and all sibling tasks. |
| `virtual` | 883 | 2.37x | 72.2 | 24 | Shares one JVM: `System.exit(1)` or native crash kills the entire JVM and all sibling virtual threads. |
| `process` | 1875 | 1.12x | 0.1 | 24 | Isolated per-branch JVM (Task 4 drill, `lab06/process-run.md`): one branch crashing (`exit 1`) or hanging (killed after 10 s timeout) leaves the coordinator and the other two branch JVMs intact. |

*(Note: `peak threads` counts only the parent JVM. The `24` reported for `process` is because the 16 virtual-thread carrier threads created during the preceding `virtual` phase remain alive in the parent JVM.)*

## Explaining the Two Surprising Numbers

1. **Why does `process` show almost `0 %` CPU (`0.1 %`)?**
   `CpuMeter` reads `OperatingSystemMXBean.getProcessCpuTime()` for the **parent coordinator JVM only**. In `ProcessReportEngine`, the parent does almost no computation—it launches three child JVMs, blocks waiting for their stdout/exit codes, and parses three `SUMMARY` lines. Nearly all of the CPU work (reading 90 CSV files and aggregating ~1.8 million rows) happens inside the three child `WorkerMain` JVMs, whose CPU time is invisible to the parent's `CpuMeter`.

2. **Why is `process` slower than `pool-16` (`1875–2004 ms`, `1.04–1.12x` vs `900–989 ms`, `2.11–2.33x`)?**
   Two factors limit `ProcessReportEngine`:
   - **Limited parallelism per worker:** Each child `WorkerMain` processes its entire branch (30 day files) using **one thread**, so at most 3 worker threads run concurrently across the 3 branches, whereas `pool-16` spreads all 90 day files across 16 threads.
   - **Cold JVM startup on every run:** Every measured run spawns 3 brand-new OS processes and JVMs from scratch, paying process-creation, classloading, and un-warmed JIT compilation overhead on each invocation—unlike `pool-16`, whose single JVM is already warm after the warm-up run.
