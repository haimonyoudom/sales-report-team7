package edu.itc.salesreport.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Compares ArrayBlockingQueue, BoundedBuffer (wait/notifyAll), and
 * ConditionBuffer (ReentrantLock + two Conditions) under a 4-producer /
 * 4-consumer workload using Task 3's timing method: 1 warm-up run,
 * 5 measured runs, median reported.
 *
 * Usage: BufferTiming [itemsPerProducer] [capacity]
 */
public final class BufferTiming {
    private static final int PRODUCERS = 4;
    private static final int CONSUMERS = 4;
    private static final long POISON = -1L;

    interface QueueAdapter<T> {
        void put(T item) throws InterruptedException;
        T take() throws InterruptedException;
    }

    public static void main(String[] args) throws Exception {
        int itemsPerProducer = args.length > 0 ? Integer.parseInt(args[0]) : 50_000;
        int capacity = args.length > 1 ? Integer.parseInt(args[1]) : 16;
        long expected = (long) PRODUCERS * itemsPerProducer * (itemsPerProducer + 1) / 2;

        System.out.printf("producers=%d consumers=%d itemsPerProducer=%d capacity=%d cores=%d%n",
                PRODUCERS, CONSUMERS, itemsPerProducer, capacity,
                Runtime.getRuntime().availableProcessors());
        System.out.println("queue                median ms  all runs");

        time("ArrayBlockingQueue", itemsPerProducer, expected, () -> {
            ArrayBlockingQueue<Long> q = new ArrayBlockingQueue<>(capacity);
            return new QueueAdapter<>() {
                @Override public void put(Long item) throws InterruptedException { q.put(item); }
                @Override public Long take() throws InterruptedException { return q.take(); }
            };
        });

        time("BoundedBuffer", itemsPerProducer, expected, () -> {
            BoundedBuffer<Long> q = new BoundedBuffer<>(capacity);
            return new QueueAdapter<>() {
                @Override public void put(Long item) throws InterruptedException { q.put(item); }
                @Override public Long take() throws InterruptedException { return q.take(); }
            };
        });

        time("ConditionBuffer", itemsPerProducer, expected, () -> {
            ConditionBuffer<Long> q = new ConditionBuffer<>(capacity);
            return new QueueAdapter<>() {
                @Override public void put(Long item) throws InterruptedException { q.put(item); }
                @Override public Long take() throws InterruptedException { return q.take(); }
            };
        });
    }

    @FunctionalInterface
    interface QueueFactory {
        QueueAdapter<Long> create();
    }

    private static void time(String name, int itemsPerProducer, long expected,
                             QueueFactory factory) throws InterruptedException {
        runOnce(factory.create(), itemsPerProducer, expected); // 1 warm-up run
        long[] ms = new long[5];
        for (int i = 0; i < ms.length; i++) {
            QueueAdapter<Long> q = factory.create();
            long start = System.nanoTime();
            runOnce(q, itemsPerProducer, expected);
            ms[i] = (System.nanoTime() - start) / 1_000_000;
        }
        Arrays.sort(ms);
        System.out.printf("%-20s %9d  %s%n", name, ms[2], Arrays.toString(ms));
    }

    private static void runOnce(QueueAdapter<Long> q, int itemsPerProducer, long expected)
            throws InterruptedException {
        AtomicLong received = new AtomicLong();
        List<Thread> producers = new ArrayList<>(PRODUCERS);
        for (int p = 0; p < PRODUCERS; p++) {
            producers.add(Thread.ofPlatform().start(() -> {
                try {
                    for (long i = 1; i <= itemsPerProducer; i++) {
                        q.put(i);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }
        List<Thread> consumers = new ArrayList<>(CONSUMERS);
        for (int c = 0; c < CONSUMERS; c++) {
            consumers.add(Thread.ofPlatform().start(() -> {
                try {
                    for (Long x = q.take(); x != POISON; x = q.take()) {
                        received.addAndGet(x);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }
        for (Thread t : producers) {
            t.join();
        }
        for (int c = 0; c < CONSUMERS; c++) {
            q.put(POISON);
        }
        for (Thread t : consumers) {
            t.join();
        }
        if (received.get() != expected) {
            throw new AssertionError("Expected " + expected + " but got " + received.get());
        }
    }
}
