# Task 3: computing work

## Method

`CpuBenchmark` runs the normal (CPU-bound, local disk cached by the OS) report engine on `data-big` (90 day files for `2026-09`) with fixed pools of `1, 2, 4, 8, 32, 64, 256` platform threads and with virtual threads (`Executors::newVirtualThreadPerTaskExecutor`). Each configuration performs **1 warm-up run** followed by **5 measured runs**, reporting the median elapsed time and average process CPU utilisation from `CpuMeter`. Every run (including the warm-up) is verified against `SequentialReportEngine` via `ReportCheck.requireSameTotals`. The entire benchmark was executed twice.

## Hardware

- **CPU:** Intel(R) Core(TM) i9-14900HX (24 physical cores: 8 P-cores + 16 E-cores, 32 logical CPUs)
- **RAM:** 16 GB
- **OS:** Windows 11 (`Microsoft Windows NT 10.0.26300.0`)
- **JDK:** OpenJDK 25.0.2 (`build 25.0.2+10-69`, default JVM settings)

## Results

### Set 1

| Engine | Median (ms) | Speed-up | CPU % |
| --- | ---: | ---: | ---: |
| `pool-1` | 1063 | 1.00x | 7.3 |
| `pool-2` | 608 | 1.75x | 13.2 |
| `pool-4` | 415 | 2.56x | 22.9 |
| `pool-8` | 373 | 2.85x | 32.8 |
| `pool-32` | 390 | 2.73x | 70.2 |
| `pool-64` | 425 | 2.50x | 72.3 |
| `pool-256` | 444 | 2.39x | 68.7 |
| `virtual` | 430 | 2.47x | 63.9 |

### Set 2

| Engine | Median (ms) | Speed-up | CPU % |
| --- | ---: | ---: | ---: |
| `pool-1` | 1093 | 1.00x | 7.3 |
| `pool-2` | 608 | 1.80x | 14.0 |
| `pool-4` | 396 | 2.76x | 22.0 |
| `pool-8` | 378 | 2.89x | 33.1 |
| `pool-32` | 376 | 2.91x | 70.4 |
| `pool-64` | 433 | 2.52x | 67.5 |
| `pool-256` | 432 | 2.53x | 70.2 |
| `virtual` | 420 | 2.60x | 66.1 |

## Speed-up vs. ideal (Set 2)

> Ideal line follows `1, 2, 4, 8` and then flattens at `24` (physical cores on the i9-14900HX).

```mermaid
xychart-beta
    title "CPU-bound report: measured speed-up (bars) vs ideal (line)"
    x-axis ["pool-1", "pool-2", "pool-4", "pool-8", "pool-32", "pool-64", "pool-256", "virtual"]
    y-axis "Speed-up (x)" 0 --> 26
    bar [1.00, 1.80, 2.76, 2.89, 2.91, 2.52, 2.53, 2.60]
    line [1, 2, 4, 8, 24, 24, 24, 24]
```

## Questions

**(a) From which pool size does the speed-up stop growing?**

The speed-up climbs quickly from 1 to 8 threads (`1.00x` → `1.75–1.80x` → `2.56–2.76x` → `2.85–2.89x`) and essentially **plateaus at `pool-8`** (373 ms in Set 1, 378 ms in Set 2). Moving from 8 to 32 threads roughly doubles CPU usage (`33%` → `70%`) with no meaningful gain (`390 ms` / `2.73x` in Set 1, `376 ms` / `2.91x` in Set 2), and larger pools (`pool-64`, `pool-256`) get slightly slower (`425–444 ms`, `2.39–2.53x`).

**(b) Why is it far below the ideal, even though the CPU is 50 to 70 % busy?**

Three factors cap the speed-up near `2.9x` instead of `24x`:
1. **Garbage collection:** Parsing ~1.8 million rows creates millions of short-lived `String`, `LocalDate`, and `BigDecimal` objects. Even `pool-1` already uses **7.3 %** of 32 logical CPUs (~2.3 CPUs) because G1 GC threads work in parallel with the single worker thread. With more worker threads, allocation rate and GC pause/copy overhead rise sharply (burning CPU without reducing wall time).
2. **Shared memory bandwidth:** All worker threads read cached CSV data and allocate/copy objects through the same RAM and shared L3 cache, so memory bandwidth saturates long before all 24 physical cores can stay productively fed.
3. **Sequential (non-parallel) work (Amdahl's law):** Creating/closing the `ExecutorService` pool each run, listing files, reading futures in order, merging `BranchTotals` (including large `HashSet<String>` receipt sets), and assembling the final `MonthlyReport` run sequentially on `main`. That serial fraction limits the maximum achievable speed-up regardless of how many worker threads are added.

**(c) Do virtual threads help here? Why or why not?**

No. Virtual threads achieved `420–430 ms` (`2.47–2.60x`, `63.9–66.1%` CPU), which is slower than `pool-8` (`373–378 ms`, `2.85–2.89x`) and uses twice as much CPU. Virtual threads only help when tasks spend most of their time **waiting** (blocking I/O) so they can unmount from their carrier thread. Here the tasks are CPU- and memory-bound, so they stay pinned to the 32 platform carrier threads and pay extra scheduling/GC overhead with no waiting time to overlap.

## Decision

For computing work on our machine we choose a pool of **8 threads**, because it reaches the full peak speed-up (`373–378 ms`, `2.85–2.89x`) while keeping CPU usage at only ~`33%`, whereas `pool-32` doubles CPU usage to `70%` for the same speed and larger pools or virtual threads are slower.
