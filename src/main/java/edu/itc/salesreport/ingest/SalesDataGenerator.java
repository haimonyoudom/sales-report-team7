package edu.itc.salesreport.ingest;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Seeded generator: data/yyyy-MM/BRANCH-yyyy-MM-dd.csv. Same seed, same files. */
public final class SalesDataGenerator {
    public static final List<String> BRANCHES = List.of("PNH", "REP", "BTB");
    public static final String HEADER = "branch,date,receipt_no,sku,"
            + "product_name,category,quantity,unit_price,discount,payment_method";

    record Product(String sku, String name, String category, double price) { }

    static final List<Product> CATALOG = List.of(
        new Product("SKU-1001", "Jasmine Rice 5kg", "Grocery", 6.50),
        new Product("SKU-1002", "Fish Sauce 700ml", "Grocery", 1.80),
        new Product("SKU-1003", "Palm Sugar 1kg", "Grocery", 2.40),
        new Product("SKU-1004", "Instant Noodles x5", "Grocery", 1.20),
        new Product("SKU-1005", "Kampot Pepper 100g", "Grocery", 4.90),
        new Product("SKU-2001", "Angkor Beer 330ml", "Beverages", 0.85),
        new Product("SKU-2002", "Mineral Water 1.5L", "Beverages", 0.50),
        new Product("SKU-2003", "Iced Coffee Can", "Beverages", 0.95),
        new Product("SKU-2004", "Coconut Juice 1L", "Beverages", 1.60),
        new Product("SKU-3001", "Laundry Powder 3kg", "Household", 7.20),
        new Product("SKU-3002", "Dish Soap 800ml", "Household", 1.90),
        new Product("SKU-3003", "Mosquito Coil x10", "Household", 1.10),
        new Product("SKU-4001", "Shampoo 400ml", "Personal Care", 3.60),
        new Product("SKU-4002", "Toothpaste 150g", "Personal Care", 1.70),
        new Product("SKU-4003", "Sunscreen SPF50", "Personal Care", 8.90),
        new Product("SKU-5001", "USB-C Cable 1m", "Electronics", 3.50),
        new Product("SKU-5002", "Power Bank 10000mAh", "Electronics", 19.90),
        new Product("SKU-5003", "LED Bulb 9W", "Electronics", 1.95),
        new Product("SKU-6001", "Notebook A5", "Stationery", 0.90),
        new Product("SKU-6002", "Ballpoint Pen x10", "Stationery", 1.50));

    static final String[] PAYMENTS = {"CASH", "CASH", "CARD", "KHQR", "KHQR"};

    public List<Path> generate(YearMonth month, int rowsPerDay, long seed,
                               Path dataDir) {
        Path dir = dataDir.resolve(month.toString());
        List<Path> files = new ArrayList<>();
        try {
            Files.createDirectories(dir);
            for (String branch : BRANCHES) {
                for (int d = 1; d <= month.lengthOfMonth(); d++) {
                    LocalDate day = month.atDay(d);
                    Path file = dir.resolve(branch + "-" + day + ".csv");
                    long fileSeed = seed * 31 + branch.hashCode() * 17L + d;
                    writeDay(file, branch, day, rowsPerDay,
                            new Random(fileSeed));
                    files.add(file);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return files;
    }

    private void writeDay(Path file, String branch, LocalDate day,
                          int rows, Random rnd) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(file,
                StandardCharsets.UTF_8)) {
            w.write(HEADER);
            w.newLine();
            int written = 0;
            int receipt = 0;
            while (written < rows) {
                receipt++;
                String receiptNo = "%s-%06d".formatted(branch, receipt);
                String pay = PAYMENTS[rnd.nextInt(PAYMENTS.length)];
                int lines = 1 + rnd.nextInt(5);
                for (int i = 0; i < lines && written < rows; i++, written++) {
                    Product p = CATALOG.get(rnd.nextInt(CATALOG.size()));
                    int qty = 1 + rnd.nextInt(4);
                    // about 1 row in 5,000 is invalid (quantity 0)
                    if (rnd.nextInt(5_000) == 0) qty = 0;
                    double disc = rnd.nextInt(10) == 0 ? p.price() * 0.1 : 0;
                    w.write(String.format(Locale.ROOT,
                            "%s,%s,%s,%s,%s,%s,%d,%.2f,%.2f,%s",
                            branch, day, receiptNo, p.sku(), p.name(),
                            p.category(), qty, p.price(), disc, pay));
                    w.newLine();
                }
            }
        }
    }

    /** Usage: SalesDataGenerator [yyyy-MM] [rowsPerDay] [dataDir] */
    public static void main(String[] args) {
        YearMonth month = YearMonth.parse(args.length > 0 ? args[0] : "2026-09");
        int rows = args.length > 1 ? Integer.parseInt(args[1]) : 5_000;
        Path dir = Path.of(args.length > 2 ? args[2] : "data");
        long t0 = System.nanoTime();
        List<Path> files = new SalesDataGenerator()
                .generate(month, rows, 42L, dir);
        System.out.printf("generated %d files, %d rows/day in %d ms%n",
                files.size(), rows, (System.nanoTime() - t0) / 1_000_000);
    }
}
