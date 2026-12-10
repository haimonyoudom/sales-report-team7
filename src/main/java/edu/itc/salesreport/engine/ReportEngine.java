package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;

/** Generates a MonthlyReport from one month of CSV files. */
public interface ReportEngine {
    MonthlyReport generate(YearMonth month, Path dataDir);
}
