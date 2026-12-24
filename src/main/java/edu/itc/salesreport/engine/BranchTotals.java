package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.CsvTransactionParser;
import edu.itc.salesreport.ingest.InvalidRowException;
import edu.itc.salesreport.ingest.TransactionParser;
import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.PaymentMethod;
import edu.itc.salesreport.model.ProductTotal;
import edu.itc.salesreport.model.SaleTransaction;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Running totals for one branch (or one file). NOT thread-safe:
 * give each task its own BranchTotals and merge them afterwards.
 */
public final class BranchTotals {
    private BigDecimal revenue = BigDecimal.ZERO;
    private BigDecimal discounts = BigDecimal.ZERO;
    private long rows;
    private long invalidRows;
    private final Set<String> receipts = new HashSet<>();
    private final Map<String, BigDecimal> byCategory = new TreeMap<>();
    private final Map<PaymentMethod, BigDecimal> byPayment =
            new EnumMap<>(PaymentMethod.class);
    private final Map<String, ProductTotal> byProduct = new HashMap<>();

    /** Parses data rows (no header) and adds them up. */
    public static BranchTotals fromRows(List<String> dataRows) {
        TransactionParser parser = new CsvTransactionParser();
        BranchTotals totals = new BranchTotals();
        for (String line : dataRows) {
            try {
                totals.add(parser.parse(line));
            } catch (InvalidRowException e) {
                totals.invalidRows++;
            }
        }
        return totals;
    }

    public void add(SaleTransaction t) {
        BigDecimal r = t.revenue();
        rows++;
        revenue = revenue.add(r);
        discounts = discounts.add(t.discount());
        // receipt numbers restart every day, so the date is part of the key
        receipts.add(t.date() + "/" + t.receiptNo());
        byCategory.merge(t.category(), r, BigDecimal::add);
        byPayment.merge(t.paymentMethod(), r, BigDecimal::add);
        byProduct.merge(t.sku(),
                new ProductTotal(t.sku(), t.productName(), r, t.quantity()),
                BranchTotals::plus);
    }

    public void merge(BranchTotals o) {
        rows += o.rows;
        invalidRows += o.invalidRows;
        revenue = revenue.add(o.revenue);
        discounts = discounts.add(o.discounts);
        receipts.addAll(o.receipts);
        o.byCategory.forEach((k, v) -> byCategory.merge(k, v, BigDecimal::add));
        o.byPayment.forEach((k, v) -> byPayment.merge(k, v, BigDecimal::add));
        o.byProduct.forEach((k, v) ->
                byProduct.merge(k, v, BranchTotals::plus));
    }

    private static ProductTotal plus(ProductTotal a, ProductTotal b) {
        return new ProductTotal(a.sku(), a.productName(),
                a.revenue().add(b.revenue()), a.quantity() + b.quantity());
    }

    public BranchSummary toSummary(String branch) {
        List<ProductTotal> top10 = byProduct.values().stream()
                .sorted(Comparator.comparing(ProductTotal::revenue).reversed()
                        .thenComparing(ProductTotal::sku))
                .limit(10)
                .toList();
        return new BranchSummary(branch, revenue, discounts, receipts.size(),
                Map.copyOf(byCategory), top10, Map.copyOf(byPayment));
    }

    public BigDecimal revenue() { return revenue; }
    public long rows() { return rows; }
    public long invalidRows() { return invalidRows; }
}
