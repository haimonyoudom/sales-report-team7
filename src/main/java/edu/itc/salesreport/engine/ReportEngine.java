package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;

public interface ReportEngine {
    MonthlyReport generate(YearMonth month, Path dataDir);
}
