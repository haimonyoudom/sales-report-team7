package edu.itc.salesreport.ingest;

import edu.itc.salesreport.engine.BranchTotals;
import edu.itc.salesreport.engine.DataFiles;
import java.io.BufferedReader;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.SubmissionPublisher;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lab-06 challenge: a fast reader and a slow parser, with and without
 * back-pressure. Usage: FlowIngestion flow|unbounded [dataDir] [buffer] [batch]
 */
public final class FlowIngestion {
    static final int BATCH = 256;

    /** The parser also saves each batch somewhere slow: 1 ms per batch. */
    static void slowSave() {
        try {
            Thread.sleep(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Parses rows; asks for BATCH rows at a time (back-pressure). */
    public static final class ParsingSubscriber
            implements Flow.Subscriber<String> {
        private final int batch;
        private final List<String> rows = new ArrayList<>();
        public final BranchTotals totals = new BranchTotals();
        public final CountDownLatch done = new CountDownLatch(1);
        private Flow.Subscription subscription;
        private int left;

        public ParsingSubscriber(int batch) {
            this.batch = batch;
        }

        @Override
        public void onSubscribe(Flow.Subscription s) {
            subscription = s;
            left = batch;
            subscription.request(batch);
        }

        @Override
        public void onNext(String row) {
            rows.add(row);
            if (--left == 0) {
                totals.merge(BranchTotals.fromRows(rows));
                rows.clear();
                slowSave();
                left = batch;
                subscription.request(batch);
            }
        }

        @Override
        public void onError(Throwable t) {
            t.printStackTrace();
            done.countDown();
        }

        @Override
        public void onComplete() {
            totals.merge(BranchTotals.fromRows(rows));
            done.countDown();
        }
    }

    static List<Path> allFiles(YearMonth month, Path data) {
        List<Path> files = new ArrayList<>();
        for (String b : SalesDataGenerator.BRANCHES) {
            files.addAll(DataFiles.files(month, data, b));
        }
        return files;
    }

    /** With back-pressure: submit() blocks while the buffer is full. */
    public static Result withFlow(List<Path> files, int buffer, int batch)
            throws Exception {
        ParsingSubscriber parser = new ParsingSubscriber(batch);
        long maxBuffered = 0;
        try (SubmissionPublisher<String> reader =
                     new SubmissionPublisher<>(ForkJoinPool.commonPool(), buffer)) {
            reader.subscribe(parser);
            for (Path f : files) {
                try (BufferedReader in = Files.newBufferedReader(f)) {
                    in.readLine(); // header
                    String row;
                    while ((row = in.readLine()) != null) {
                        // submit returns an estimate of rows not yet taken
                        maxBuffered = Math.max(maxBuffered,
                                reader.submit(row));
                    }
                }
            }
        }
        parser.done.await();
        return new Result(parser.totals, maxBuffered);
    }

    /** Without back-pressure: the reader never waits. */
    public static Result unbounded(List<Path> files) throws Exception {
        return unbounded(files, BATCH);
    }

    /** Without back-pressure with configurable batch size. */
    public static Result unbounded(List<Path> files, int batch) throws Exception {
        ConcurrentLinkedQueue<String> queue = new ConcurrentLinkedQueue<>();
        AtomicBoolean finished = new AtomicBoolean(false);
        BranchTotals totals = new BranchTotals();
        Thread consumer = Thread.ofPlatform().start(() -> {
            List<String> rows = new ArrayList<>();
            while (true) {
                String row = queue.poll();
                if (row == null) {
                    if (finished.get() && queue.isEmpty()) break;
                    Thread.onSpinWait();
                    continue;
                }
                rows.add(row);
                if (rows.size() == batch) {
                    totals.merge(BranchTotals.fromRows(rows));
                    rows.clear();
                    slowSave();
                }
            }
            totals.merge(BranchTotals.fromRows(rows));
        });
        long maxBuffered = 0;
        long count = 0;
        for (Path f : files) {
            try (BufferedReader in = Files.newBufferedReader(f)) {
                in.readLine();
                String row;
                while ((row = in.readLine()) != null) {
                    queue.add(row);
                    if (++count % 1000 == 0) {
                        maxBuffered = Math.max(maxBuffered, queue.size());
                    }
                }
            }
        }
        finished.set(true);
        consumer.join();
        return new Result(totals, maxBuffered);
    }

    public record Result(BranchTotals totals, long maxBuffered) { }

    static long peakHeapMb() {
        long bytes = 0;
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.HEAP) {
                bytes += pool.getPeakUsage().getUsed();
            }
        }
        return bytes / (1024 * 1024);
    }

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "flow";
        Path data = Path.of(args.length > 1 ? args[1] : "data");
        int buffer = args.length > 2 ? Integer.parseInt(args[2]) : 256;
        int batch = args.length > 3 ? Integer.parseInt(args[3]) : BATCH;
        List<Path> files = allFiles(YearMonth.of(2026, 9), data);
        long t0 = System.nanoTime();
        Result r = mode.equals("flow")
                ? withFlow(files, buffer, batch)
                : unbounded(files, batch);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("%-9s buffer=%-4d batch=%-4d rows=%,d revenue=%s "
                + "max buffered=%,d wall=%,d ms peak heap=%,d MB%n",
                mode, mode.equals("flow") ? buffer : -1, batch,
                r.totals().rows(), r.totals().revenue(),
                r.maxBuffered(), ms, peakHeapMb());
    }

    private FlowIngestion() { }
}
