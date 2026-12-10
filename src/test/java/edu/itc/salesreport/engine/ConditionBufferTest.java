package edu.itc.salesreport.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.RepeatedTest;

class ConditionBufferTest {
    static final int PRODUCERS = 4;
    static final int CONSUMERS = 4;
    static final int ITEMS = 25_000;          // per producer
    static final long POISON = -1L;

    @RepeatedTest(10)
    void everyItemArrivesExactlyOnce() {
        ConditionBuffer<Long> buffer = new ConditionBuffer<>(16);
        AtomicLong received = new AtomicLong();
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            List<Thread> threads = new ArrayList<>();
            for (int p = 0; p < PRODUCERS; p++) {
                threads.add(Thread.ofPlatform().start(() -> {
                    try {
                        for (long i = 1; i <= ITEMS; i++) {
                            buffer.put(i);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }
            List<Thread> consumers = new ArrayList<>();
            for (int c = 0; c < CONSUMERS; c++) {
                consumers.add(Thread.ofPlatform().start(() -> {
                    try {
                        for (Long x = buffer.take(); x != POISON;
                                x = buffer.take()) {
                            received.addAndGet(x);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }
            for (Thread t : threads) {
                t.join();
            }
            for (int c = 0; c < CONSUMERS; c++) {
                buffer.put(POISON);          // one poison pill each
            }
            for (Thread t : consumers) {
                t.join();
            }
        });
        long perProducer = (long) ITEMS * (ITEMS + 1) / 2;
        assertEquals(PRODUCERS * perProducer, received.get());
    }
}
