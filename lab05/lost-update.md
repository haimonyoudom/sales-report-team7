# Task 1 — See the lost update

**CPU:**  AMD Ryzen 9 8945HS W— 8 cores, 16 logical processors.

The single-threaded baseline is the oracle. The reference environment used an Intel i7-13700F (24 hardware threads); results below are the lecturer's reference results, not measurements from this computer.

| Run | Threads | Rows per file | Wrong runs (out of 20) | Lowest rows seen | Expected valid rows |
| --- | ------: | ------------: | ---------------------: | ---------------: | ------------------: |
| 1   |       1 |            50 |                      0 |            4,500 |               4,500 |
| 2   |       2 |            50 |                     20 |            3,317 |               4,500 |
| 3   |       8 |            50 |                     20 |            1,330 |               4,500 |
| 4   |       8 |           500 |                     20 |            7,329 |              44,987 |

Expected chain revenue for 50 rows per file: **$47,043.42**. For 500 rows per file, the generator intentionally creates occasional invalid rows, so 44,987 of 45,000 rows are valid.

## One lost-update timeline

Assume `rows` currently equals 41. Both threads execute `rows++`.

| T1                   | T2                   |
| -------------------- | -------------------- |
| Reads `rows` → 41 |                      |
|                      | Reads `rows` → 41 |
| Adds 1 → 42         |                      |
|                      | Adds 1 → 42         |
| Writes `rows = 42` |                      |
|                      | Writes `rows = 42` |

The correct result should be 43, but the final value is 42: one increment was lost.

## Why one thread works and multiple threads lose updates

With one thread, each read-modify-write sequence finishes before the next begins, so every update is applied in order. With multiple threads, their reads and writes can interleave, causing them to overwrite each other's results; more concurrent work creates more opportunities for lost updates.

## Commands to record your machine's actual results

Run these from the project root after compiling:

```bash
java -cp target/classes edu.itc.salesreport.engine.LostUpdateExperiment unsafe 20 1 50
java -cp target/classes edu.itc.salesreport.engine.LostUpdateExperiment unsafe 20 2 50
java -cp target/classes edu.itc.salesreport.engine.LostUpdateExperiment unsafe 20 8 50
java -cp target/classes edu.itc.salesreport.engine.LostUpdateExperiment unsafe 20 8 500
```

Replace the reference table's CPU and result values with your own measurements before submission.
