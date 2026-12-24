package edu.itc.salesreport.engine;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pretends the day files are on a slow branch server: reading one page
 * of 500 rows costs one blocking wait (Thread.sleep) of 20 ms.
 * The file content is cached, so only the wait is "slow".
 */
public final class SlowStorage {
    public static final int PAGE_ROWS = 500;

    private final Duration waitPerPage;
    private final Map<Path, List<String>> cache = new ConcurrentHashMap<>();

    public SlowStorage(Duration waitPerPage) {
        this.waitPerPage = waitPerPage;
    }

    private List<String> rows(Path file) {
        return cache.computeIfAbsent(file, DataFiles::dataRows);
    }

    public int pageCount(Path file) {
        return (rows(file).size() + PAGE_ROWS - 1) / PAGE_ROWS;
    }

    /** Blocks like a network read, then returns the rows of one page. */
    public List<String> readPage(Path file, int page)
            throws InterruptedException {
        Thread.sleep(waitPerPage);
        List<String> rows = rows(file);
        int from = page * PAGE_ROWS;
        return rows.subList(from, Math.min(rows.size(), from + PAGE_ROWS));
    }
}
