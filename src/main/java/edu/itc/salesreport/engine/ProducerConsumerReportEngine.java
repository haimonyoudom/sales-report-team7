package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.CsvTransactionParser;
import edu.itc.salesreport.ingest.InvalidRowException;
import edu.itc.salesreport.ingest.TransactionParser;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Producer-consumer report engine backed by our own BoundedBuffer (Challenge).
 * A producer reads each monthly CSV file and puts it into the bounded buffer,
 * then sends one poison pill per consumer. Each consumer parses chunks into
 * its own private BranchAccumulators; the main thread merges them at the end.
 */
public final class ProducerConsumerReportEngine implements ReportEngine {
    private record FileChunk(String fileName, String branch, List<String> lines) {}
    private record ConsumerResult(Map<String, BranchAccumulator> branches, List<String> invalid) {}

    private static final FileChunk POISON = new FileChunk("", "", List.of());

    private final TransactionParser parser = new CsvTransactionParser();
    private final int consumers;
    private final int queueCapacity;

    public ProducerConsumerReportEngine(int consumers) {
        this(consumers, 8);
    }

    public ProducerConsumerReportEngine(int consumers, int queueCapacity) {
        if (consumers <= 0) {
            throw new IllegalArgumentException("consumers must be positive: " + consumers);
        }
        if (queueCapacity <= 0) {
            throw new IllegalArgumentException("queueCapacity must be positive: " + queueCapacity);
        }
        this.consumers = consumers;
        this.queueCapacity = queueCapacity;
    }

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        List<Path> files = MonthFiles.files(month, dataDir);
        BoundedBuffer<FileChunk> buffer = new BoundedBuffer<>(queueCapacity);
        ExecutorService producerPool = Executors.newSingleThreadExecutor();
        ExecutorService consumerPool = Executors.newFixedThreadPool(consumers);
        try {
            List<Future<ConsumerResult>> consumerFutures = new ArrayList<>(consumers);
            for (int c = 0; c < consumers; c++) {
                consumerFutures.add(consumerPool.submit(() -> consume(buffer)));
            }
            Future<?> producerFuture = producerPool.submit(() -> produce(files, buffer));

            producerFuture.get(60, TimeUnit.SECONDS);

            Map<String, BranchAccumulator> branches = new TreeMap<>();
            List<String> invalidRows = new ArrayList<>();
            for (Future<ConsumerResult> f : consumerFutures) {
                ConsumerResult result = f.get(60, TimeUnit.SECONDS);
                result.branches().forEach((branch, acc) ->
                        branches.computeIfAbsent(branch, b -> new BranchAccumulator()).merge(acc));
                invalidRows.addAll(result.invalid());
            }
            return ReportAssembler.assemble(month, branches,
                    invalidRows.stream().sorted().toList());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        } catch (TimeoutException e) {
            throw new IllegalStateException("producer-consumer engine timed out", e);
        } finally {
            producerPool.shutdownNow();
            consumerPool.shutdownNow();
        }
    }

    private void produce(List<Path> files, BoundedBuffer<FileChunk> buffer) {
        try {
            for (Path file : files) {
                String name = file.getFileName().toString();
                String branch = MonthFiles.branchOf(file);
                List<String> lines = MonthFiles.readLines(file);
                buffer.put(new FileChunk(name, branch, lines));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            for (int c = 0; c < consumers; c++) {
                try {
                    buffer.put(POISON);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private ConsumerResult consume(BoundedBuffer<FileChunk> buffer) {
        Map<String, BranchAccumulator> branches = new TreeMap<>();
        List<String> invalid = new ArrayList<>();
        try {
            while (true) {
                FileChunk chunk = buffer.take();
                if (chunk == POISON) {
                    break;
                }
                BranchAccumulator acc = branches.computeIfAbsent(
                        chunk.branch(), b -> new BranchAccumulator());
                List<String> lines = chunk.lines();
                for (int i = 1; i < lines.size(); i++) {
                    try {
                        acc.add(parser.parse(lines.get(i)));
                    } catch (InvalidRowException e) {
                        invalid.add("invalid row " + chunk.fileName() + ":" + (i + 1));
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new ConsumerResult(branches, invalid);
    }
}
