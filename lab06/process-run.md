# Task 4: worker processes, crash and hang drills

## Step 2 — Single worker (`WorkerMain`)

```text
$ java -cp target/classes edu.itc.salesreport.ipc.WorkerMain PNH 2026-09 data
[worker 24152] PNH started
SUMMARY|branch=PNH|revenue=1355958.75|discounts=5566.50|receipts=50046|cat.Beverages=73179.14|cat.Electronics=468835.85|cat.Grocery=315918.19|cat.Household=190749.54|cat.Personal Care=262324.60|cat.Stationery=44951.43
[worker 24152] PNH done, 149969 rows
EXIT_CODE=0

$ java -cp target/classes edu.itc.salesreport.ipc.WorkerMain PNH
usage: WorkerMain BRANCH yyyy-MM dataDir
EXIT_CODE=2

$ java -cp target/classes edu.itc.salesreport.ipc.WorkerMain XYZ 2026-09 data
[worker 5340] XYZ started
[worker 5340] no files for XYZ
EXIT_CODE=3
```

## Step 4 — Normal parent run (`ProcessReportEngine`)

```text
$ java -cp target/classes edu.itc.salesreport.ipc.ProcessReportEngine data
parent pid 18368
[worker 13216] PNH started
[worker 19488] REP started
[worker 24652] BTB started
[worker 13216] PNH done, 149969 rows
[worker 19488] REP done, 149970 rows
[worker 24652] BTB done, 149966 rows
PNH pid 13216 exit 0 revenue 1355958.75
REP pid 19488 exit 0 revenue 1357597.86
BTB pid 24652 exit 0 revenue 1359435.98
3 workers finished in 424 ms
```

All three branch revenues match the baseline (`PNH 1355958.75`, `REP 1357597.86`, `BTB 1359435.98`).

## Step 5 — Fault drills

### Crash drill (`WORKER_FAIL=PNH`)

```text
parent pid 7596
[worker 15516] PNH started
Exception in thread "main" java.lang.IllegalStateException: simulated crash in PNH
	at edu.itc.salesreport.ipc.WorkerMain.failIfAsked(WorkerMain.java:51)
	at edu.itc.salesreport.ipc.WorkerMain.main(WorkerMain.java:32)
[worker 23652] REP started
[worker 12844] BTB started
[worker 12844] BTB done, 149966 rows
[worker 23652] REP done, 149970 rows
PNH pid 15516 FAILED: exit code 1
REP pid 23652 exit 0 revenue 1357597.86
BTB pid 12844 exit 0 revenue 1359435.98
3 workers finished in 369 ms
```

### Hang drill (`WORKER_HANG=REP`)

```text
parent pid 16112
[worker 19096] PNH started
[worker 18356] BTB started
[worker 12132] REP started
[worker 19096] PNH done, 149969 rows
[worker 18356] BTB done, 149966 rows
PNH pid 19096 exit 0 revenue 1355958.75
REP pid 12132 FAILED: timeout after 10 s
BTB pid 18356 exit 0 revenue 1359435.98
3 workers finished in 10364 ms
```

After the hang drill ended, `Get-Process java -ErrorAction SilentlyContinue` returned no running Java processes, confirming the killed `REP` worker (`pid 12132`) was terminated and cleaned up.

## Step 6 — Test verification (`mvn verify`)

```text
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 -- in edu.itc.salesreport.engine.EnginesMatchSequentialTest
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in edu.itc.salesreport.ipc.ProcessReportEngineTest
Results: Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## Exit codes

| Exit code | Meaning | Where seen |
| ---: | --- | --- |
| `0` | Success: branch processed and one `SUMMARY` line printed on stdout | `WorkerMain PNH 2026-09 data`, normal `ProcessReportEngine`, surviving workers in drills |
| `1` | Crash: uncaught exception in the worker JVM (`IllegalStateException`) | `WORKER_FAIL=PNH` crash drill (`PNH pid 15516`) |
| `2` | Usage error: wrong number of command-line arguments | `WorkerMain PNH` |
| `3` | No data: no CSV files found for the requested branch and month | `WorkerMain XYZ 2026-09 data` |
| Killed (timeout) | Child exceeded the parent's timeout and was stopped with `destroyForcibly()` | `WORKER_HANG=REP` hang drill (`REP pid 12132`) |

## Process isolation

When `PNH` crashed with exit code `1`, `REP` and `BTB` ran to completion in their own separate JVMs and returned their exact revenues (`1357597.86` and `1359435.98`) with exit code `0`. If all three branches had been threads inside a single JVM and the `PNH` task had called `System.exit(1)`, the entire JVM process would have terminated immediately—killing `REP`, `BTB`, and the parent coordinator with no results saved.
