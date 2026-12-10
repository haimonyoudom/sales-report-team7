package edu.itc.salesreport.engine;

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

/** Mutable, not thread-safe accumulator for one branch (or chain) of transactions. */
public final class BranchAccumulator {
    private static final class ProductAcc {
        final String sku;
        final String productName;
        BigDecimal revenue = BigDecimal.ZERO.setScale(2);
        long quantity = 0;

        ProductAcc(String sku, String productName) {
            this.sku = sku;
            this.productName = productName;
        }

        void add(BigDecimal rev, long qty) {
            revenue = revenue.add(rev);
            quantity += qty;
        }

        ProductTotal toProductTotal() {
            return new ProductTotal(sku, productName, revenue, quantity);
        }
    }

    private BigDecimal revenue = BigDecimal.ZERO.setScale(2);
    private BigDecimal discounts = BigDecimal.ZERO.setScale(2);
    private final Set<String> receipts = new HashSet<>();
    private final Map<String, BigDecimal> byCategory = new TreeMap<>();
    private final Map<PaymentMethod, BigDecimal> byPayment =
            new EnumMap<>(PaymentMethod.class);
    private final Map<String, ProductAcc> bySku = new HashMap<>();

    public void add(SaleTransaction t) {
        BigDecimal r = t.revenue();
        revenue = revenue.add(r);
        discounts = discounts.add(t.discount());
        receipts.add(t.receiptNo());
        byCategory.merge(t.category(), r, BigDecimal::add);
        byPayment.merge(t.paymentMethod(), r, BigDecimal::add);
        bySku.computeIfAbsent(t.sku(),
                k -> new ProductAcc(t.sku(), t.productName()))
                .add(r, t.quantity());
    }

    public BranchAccumulator merge(BranchAccumulator other) {
        revenue = revenue.add(other.revenue);
        discounts = discounts.add(other.discounts);
        receipts.addAll(other.receipts);
        other.byCategory.forEach((k, v) -> byCategory.merge(k, v, BigDecimal::add));
        other.byPayment.forEach((k, v) -> byPayment.merge(k, v, BigDecimal::add));
        other.bySku.forEach((sku, acc) -> bySku
                .computeIfAbsent(sku, k -> new ProductAcc(acc.sku, acc.productName))
                .add(acc.revenue, acc.quantity));
        return this;
    }

    public BranchSummary toSummary(String branch) {
        List<ProductTotal> topProducts = bySku.values().stream()
                .map(ProductAcc::toProductTotal)
                .sorted(Comparator.comparing(ProductTotal::revenue, Comparator.reverseOrder())
                        .thenComparing(ProductTotal::sku))
                .limit(10)
                .toList();
        return new BranchSummary(branch, revenue, discounts, receipts.size(),
                byCategory, topProducts, byPayment);
    }
}
