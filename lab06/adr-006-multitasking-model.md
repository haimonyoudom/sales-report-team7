# ADR-006: Multitasking model for the monthly report system

- Status: proposed
- Date: 2026-12-29
- Deciders: caro, haimonyoudom
- Reviewed by: <names of the other pair>

## Context

The Angkor Mart monthly report system ingests **90 day files** (3 branches × 30 days, ~1.8 million rows in `data-big` for `2026-09`), computes branch and category totals, renders a PDF report, serves a desktop/web report viewer UI (Lab-03), and occasionally runs analyst-supplied Python scripts.

Our measurements were collected on two team laptops running Windows 11 and JDK 25:
- **AMD Ryzen 9 5900HX** (8 physical cores, 16 logical CPUs, 16 GB RAM, Oracle JDK 25.0.1) — Task 5 four-model comparison (`lab06/comparison.md`)
- **AMD Ryzen 9 8945HS** (8 physical cores, 16 logical CPUs, 16 GB RAM, JDK 25.0.4.1) — Tasks 1 & 2 (`lab06/observations.md`, `lab06/io-results.md`)
- **Intel Core i9-14900HX** (24 physical cores, 32 logical CPUs, 16 GB RAM, OpenJDK 25.0.2) — Task 3 CPU scaling (`lab06/cpu-results.md`)

Non-negotiable rules:
1. Every engine's totals must exactly equal `SequentialReportEngine` (`ReportCheck.requireSameTotals`).
2. The PDF rendering library is **native code** and crashed the JVM twice last month; a crash or hang in PDF rendering (or in an analyst script) must not bring down the report coordinator or lose computed branch totals.

## Decision

| Part of the work | Model | Evidence (file: number) |
| --- | --- | --- |
| Download day files from branches | **Virtual threads** (`newVirtualThreadPerTaskExecutor`) | `lab06/io-results.md`: `virtual` finished 900 waiting pages in `73–75 ms` (`12,000–12,329 pages/s`, `p95 70–72 ms`) vs `pool-16` at `1,214–1,220 ms` (`738–741 pages/s`) and `pool-256` at `107–111 ms` (`8,108–8,411 pages/s`), while using only ~16 carrier threads. |
| Parse and add up the rows | **Platform thread pool** (fixed pool sized to the CPU plateau, ~8–16 threads) | `lab06/cpu-results.md`: `pool-8` hit the speed-up plateau at `373–378 ms` (`2.85–2.89x`, `32.8–33.1%` CPU), beating `virtual` (`420–430 ms`, `2.47–2.60x`, `63.9–66.1%` CPU) and avoiding oversubscription (`pool-64`/`pool-256`: `425–444 ms`). `lab06/comparison.md`: `pool-16` achieved `900–989 ms` (`2.11–2.33x`) vs `sequential` (`2,090–2,097 ms`) and `process` (`1,875–2,004 ms`). |
| Render the PDF (native library) | **Separate worker process** (`ProcessBuilder` with timeout) | `lab06/process-run.md`: in the `WORKER_FAIL=PNH` crash drill, `PNH` (`pid 15516`) exited with code `1` while `REP` (`pid 23652`, `1357597.86`) and `BTB` (`pid 12844`, `1359435.98`) completed normally (`exit 0`); in `WORKER_HANG=REP`, the hung worker (`pid 12132`) was forcibly terminated after the `10 s` timeout. |
| Report viewer UI (Lab-03) | **UI event-dispatch thread + background worker thread** (offloading report generation to the engine pool/virtual threads) | `lab06/comparison.md`: even parallel report generation takes `883–989 ms` (`sequential`: `2,090–2,097 ms`), which would visibly freeze the UI thread if run synchronously; `lab06/observations.md` shows the JVM runs `16` worker threads alongside `main` (`49` JVM threads / `53` OS threads), keeping the UI responsive while `ReportViewModel` updates on completion. |
| Run an analyst's Python script | **Separate OS process** (`ProcessBuilder` with timeout and exit-code check) | `lab06/process-run.md`: separate OS processes isolate crashes (`exit 1`) and hangs (`10 s` timeout + `destroyForcibly()`, leaving 0 stray processes) and let the coordinator invoke a non-JVM runtime (`python`) over stdin/stdout without risking the Java coordinator. |

### Target Architecture

```mermaid
flowchart LR
    C["Coordinator JVM\nProcessReportEngine"]
    PNH["PNH worker JVM"]
    REP["REP worker JVM"]
    BTB["BTB worker JVM"]
    DL["download files:\nvirtual threads"]
    PARSE["parse and add up:\nplatform pool"]
    PDF["renderer JVM\nnative PDF library"]

    C --> PNH
    PNH -. "SUMMARY line" .-> C
    C --> REP
    REP -. "SUMMARY line" .-> C
    C --> BTB
    BTB -. "SUMMARY line" .-> C
    PNH --> DL
    PNH --> PARSE
    C --> PDF
```

## Consequences

**Good:**
- **Fault isolation where it matters:** Native PDF library crashes and misbehaving analyst Python scripts are contained inside short-lived child processes (`exit != 0` or timeout kill) and cannot crash the coordinator or discard already-computed branch totals.
- **High throughput for I/O without thread bloat:** Virtual threads overlap all branch file downloads concurrently on a small number of carrier threads (`12,000+ pages/s` in `lab06/io-results.md`).
- **Predictable CPU and memory usage for parsing:** A bounded platform thread pool matches the hardware's CPU/memory-bandwidth sweet spot without GC thrashing or oversubscription (`lab06/cpu-results.md`).
- **Responsive UI:** Long-running report generation (`~0.9–2.1 s`) never blocks the Lab-03 viewer's UI thread.

**Bad (the price we accept):**
- **Process startup and IPC overhead:** Spawning a separate JVM for PDF rendering (or per-branch workers) adds cold-start latency (`lab06/comparison.md`: `process` is `1,875–2,004 ms` vs `pool-16` at `900–989 ms`) and requires maintaining a text/IPC protocol (`SummaryLine`), exit-code conventions, and timeout cleanup.
- **More moving parts:** The team must operate and monitor multiple multitasking primitives (virtual threads for I/O, bounded platform pool for CPU, child processes for untrusted/native work) instead of one uniform mechanism.

## Alternatives we rejected

1. **Run everything inside one JVM using virtual threads** — rejected because virtual threads provide **no process/memory isolation**: a crash in the native PDF library (which already happened twice last month) or a `System.exit` kills the entire JVM and loses all in-flight branch work (`lab06/comparison.md`), and virtual threads are slightly slower and use more CPU than a tuned platform pool on CPU-bound parsing (`lab06/cpu-results.md`: `virtual` `420–430 ms` at `64–66%` CPU vs `pool-8` `373–378 ms` at `33%` CPU).
2. **Use separate worker processes for every stage (downloads, parsing, and rendering)** — rejected because cold JVM startup and single-threaded per-branch execution make pure process-level parallelism nearly 2x slower than an in-process thread pool for CPU-bound parsing (`lab06/comparison.md`: `process` `1,875–2,004 ms` / `1.04–1.12x` vs `pool-16` `900–989 ms` / `2.11–2.33x`), and spawning a process per file download cannot match virtual-thread I/O concurrency (`lab06/io-results.md`: `73–75 ms` for 900 pages).
