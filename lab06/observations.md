
# Task 1: processes and threads

## Hardware

| Item         | Value                                      |
| ------------ | ------------------------------------------ |
| CPU          | AMD Ryzen 9 8945HS w/ Radeon 780M Graphics |
| Cores        | 8                                          |
| Logical CPUs | 16                                         |
| RAM          | 16 GB (15.3 GB usable)                     |
| OS           | Windows 11 Home Single Language            |
| JDK          | 25.0.4.1 LTS (HotSpot 64-Bit)              |

## Measurements (data-big)

| View (during a run)               | pool      | virtual   |
| --------------------------------- | --------- | --------- |
| "java threads" after a run / peak | 7 / 23    | 24 / 24   |
| jcmd Thread.print entries         | 49        | 49        |
| OS threads                        | 53        | 53        |
| Memory (working set)              | 3485 MB   | 3299 MB   |
| CPU % (Task Manager)              | about 70% | about 65% |
| CPU time used                     | 666781 ms | 657250 ms |
| Run duration                      | 60 s      | 60 s      |

## Threads in the dump, by kind

| Kind                                           | pool | virtual |
| ---------------------------------------------- | ---- | ------- |
| pool-...-thread-...                            | 16   | 0       |
| ForkJoinPool-... (carriers of virtual threads) | 0    | 16      |
| main                                           | 1    | 1       |
| GC Thread#...                                  | 13   | 13      |
| G1 threads (also garbage collector)            | 6    | 6       |
| C1/C2 CompilerThread                           | 3    | 2       |
| Other JVM threads                              | 10   | 11      |
| Total                                          | 49   | 49      |

## Questions

**(a) Why does the OS show more threads than "java threads"?**
"java threads" (ThreadMXBean) counts only Java threads. The OS counts every thread in
the process, including the JVM's own threads: the garbage collector threads
(GC Thread#..., G1 ...), the JIT compiler threads (C1 and C2) and the VM threads.

**(b) Which threads are yours?**
The main thread, which runs ObserveRun, and the 16 pool-34-thread-... workers that
PoolReportEngine creates to process the day files. The GC and JIT compiler threads
belong to the JVM.
In virtual mode there are no pool threads. My tasks run on virtual threads, which are
carried by ForkJoinPool threads. Thread.print does not list the virtual threads.

**(c) Why is "CPU time used" much larger than the wall time of the run?**
CPU time is added up over all threads. Many threads (the pool workers and the GC
threads) run in parallel on different logical CPUs, so one second of wall time can
use several seconds of CPU time.
