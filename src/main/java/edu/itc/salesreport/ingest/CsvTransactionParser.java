package edu.itc.salesreport.ingest;

import edu.itc.salesreport.model.PaymentMethod;
import edu.itc.salesreport.model.SaleTransaction;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Parses one data row (not the header). The data has no quoted commas. */
public final class CsvTransactionParser implements TransactionParser {
    @Override
    public SaleTransaction parse(String line) throws InvalidRowException {
        String[] f = line.split(",", -1);
        if (f.length != 10) {
            throw new InvalidRowException("expected 10 fields: " + line);
        }
        try {
            int qty = Integer.parseInt(f[6]);
            BigDecimal price = new BigDecimal(f[7]);
            BigDecimal discount = new BigDecimal(f[8]);
            if (qty <= 0 || price.signum() < 0 || discount.signum() < 0) {
                throw new InvalidRowException("bad value: " + line);
            }
            return new SaleTransaction(f[0], LocalDate.parse(f[1]), f[2],
                    f[3], f[4], f[5], qty, price, discount,
                    PaymentMethod.valueOf(f[9]));
        } catch (RuntimeException e) {
            throw new InvalidRowException(e.getMessage() + ": " + line);
        }
    }
}
