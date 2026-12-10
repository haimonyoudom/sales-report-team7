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

/** Single-threaded baseline report engine. */
public final class SequentialReportEngine implements ReportEngine {
    private final TransactionParser parser = new CsvTransactionParser();

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        List<Path> files = MonthFiles.files(month, dataDir);
        Map<String, BranchAccumulator> branches = new TreeMap<>();
        List<String> invalidRows = new ArrayList<>();
        for (Path file : files) {
            String name = file.getFileName().toString();
            BranchAccumulator acc = branches.computeIfAbsent(
                    MonthFiles.branchOf(file), b -> new BranchAccumulator());
            List<String> lines = MonthFiles.readLines(file);
            for (int i = 1; i < lines.size(); i++) {
                try {
                    acc.add(parser.parse(lines.get(i)));
                } catch (InvalidRowException e) {
                    invalidRows.add("invalid row " + name + ":" + (i + 1));
                }
            }
        }
        return ReportAssembler.assemble(month, branches,
                invalidRows.stream().sorted().toList());
    }
}
