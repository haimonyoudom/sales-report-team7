package edu.itc.salesreport.engine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

/** Small file helpers shared by the Lab-05 engines. */
public final class MonthFiles {
    private MonthFiles() {}

    /** Returns data/<yyyy-MM>/*.csv in sorted order. */
    public static List<Path> files(YearMonth month, Path dataDir) {
        try (Stream<Path> stream = Files.list(dataDir.resolve(month.toString()))) {
            return stream.filter(path -> path.toString().endsWith(".csv"))
                    .sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static List<String> readLines(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String branchOf(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.indexOf('-'));
    }
}
