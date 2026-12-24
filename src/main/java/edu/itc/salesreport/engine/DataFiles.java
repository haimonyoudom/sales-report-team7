package edu.itc.salesreport.engine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

/** Finds and reads the day files: data/yyyy-MM/BRANCH-yyyy-MM-dd.csv */
public final class DataFiles {
    private DataFiles() { }

    /** The day files of one branch, sorted by date. */
    public static List<Path> files(YearMonth month, Path dataDir,
                                   String branch) {
        Path dir = dataDir.resolve(month.toString());
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString()
                            .startsWith(branch + "-"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** All lines of a file except the header. */
    public static List<String> dataRows(Path file) {
        try {
            List<String> all = Files.readAllLines(file);
            return all.subList(1, all.size());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads, parses and adds up one day file. */
    public static BranchTotals totalsOf(Path file) {
        return BranchTotals.fromRows(dataRows(file));
    }
}
