
# Task 2: waiting work (platform pool vs virtual threads)

## Method

`IoBenchmark` reads 900 pages of 500 rows from the small data set. `SlowStorage` waits
20 ms per page. Each configuration runs in a fresh JVM: 1 warm-up run, then 5 measured
runs, median reported. The whole set was run twice. Every run matched the revenue of the
sequential engine.

## Hardware

AMD Ryzen 9 8945HS (8 cores, 16 logical CPUs), 16 GB RAM, Windows 11 Home Single
Language, JDK 25.0.4.1.

## Results

| Mode     | Set | Median (ms) | Pages/s | p50 (ms) | p95 (ms) | CPU % |
| -------- | --- | ----------- | ------- | -------- | -------- | ----- |
| pool-4   | 1   | 5959        | 151     | 2786     | 6134     | 0.5   |
| pool-4   | 2   | 4796        | 188     | 2410     | 4563     | 0.6   |
| pool-16  | 1   | 1214        | 741     | 615      | 1153     | 2.6   |
| pool-16  | 2   | 1220        | 738     | 617      | 1156     | 3.3   |
| pool-64  | 1   | 319         | 2821    | 167      | 302      | 13.7  |
| pool-64  | 2   | 320         | 2813    | 168      | 307      | 12.8  |
| pool-256 | 1   | 111         | 8108    | 56       | 103      | 55.3  |
| pool-256 | 2   | 107         | 8411    | 57       | 105      | 61.5  |
| virtual  | 1   | 75          | 12000   | 42       | 72       | 57.9  |
| virtual  | 2   | 73          | 12329   | 41       | 70       | 57.5  |

The two sets agree closely except pool-4, which was much slower in set 1. A third pool-4
run gave 4789 ms (188 pages/s, p50 2400 ms, p95 4555 ms, CPU 0.6 %), which matches set 2.
The set 1 value is therefore an outlier, probably caused by other activity on the machine.

## Throughput (set 2)

```mermaid
xychart-beta
    title "Waiting work: throughput (1,000 pages/s)"
    x-axis ["pool-4", "pool-16", "pool-64", "pool-256", "virtual"]
    y-axis "1,000 pages/s" 0 --> 13
    bar [0.19, 0.74, 2.81, 8.41, 12.33]
```

## Pool of 4: arithmetic

900 pages / 4 threads = 225 pages per thread.

- Set 2: W = 4796 ms / 225 = 21.3 ms, so 4 / 0.0213 s = about 188 pages/s.
- Set 1: W = 5959 ms / 225 = 26.5 ms, so 4 / 0.0265 s = about 151 pages/s.

W is more than 20 ms because each task also parses and adds up its 500 rows, and the OS
timer and thread scheduling can wake a sleeping thread late.

## Questions

**Why is the CPU utilisation so low for pool-4?**
Only 4 pages can be in progress at once, and each thread spends most of its time sleeping
while it waits for storage. A waiting thread uses no CPU, so the 16 logical CPUs are
almost always idle.

**Why does virtual need far fewer platform threads than pool-256 to be faster?**
When a virtual thread waits, it is unmounted from its carrier, and the carrier runs
another virtual thread. All 900 pages can wait at the same time on a few carriers
(by default one per logical CPU, 16 here). pool-256 can only have 256 pages waiting, so
it needs at least 4 rounds of 20 ms.
