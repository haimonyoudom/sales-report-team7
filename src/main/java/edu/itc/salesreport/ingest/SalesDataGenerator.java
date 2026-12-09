package edu.itc.salesreport.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Seeded: the same (month, rowsPerDay, seed) always gives the same files. */
public final class SalesDataGenerator {
    static final String HEADER = "branch,date,receipt_no,sku,product_name,"
            + "category,quantity,unit_price,discount,payment_method";
    static final List<String> BRANCHES = List.of("PNH", "REP", "BTB");
    // sku, name, category, unit price in cents
    static final String[][] CATALOG = {
        {"SKU-1001", "Jasmine Rice 5kg", "Grocery", "650"},
        {"SKU-1002", "Fish Sauce 700ml", "Grocery", "185"},
        {"SKU-1003", "Palm Sugar 1kg", "Grocery", "240"},
        {"SKU-1004", "Instant Noodles x30", "Grocery", "520"},
        {"SKU-2001", "Angkor Beer 6-pack", "Beverages", "480"},
        {"SKU-2002", "Drinking Water 1.5l", "Beverages", "55"},
        {"SKU-2003", "Iced Coffee Can", "Beverages", "95"},
        {"SKU-2004", "Coconut Juice 1l", "Beverages", "150"},
        {"SKU-3001", "Laundry Powder 3kg", "Household", "790"},
        {"SKU-3002", "Dish Soap 750ml", "Household", "210"},
        {"SKU-3003", "Mosquito Coil x10", "Household", "125"},
        {"SKU-4001", "Shampoo 400ml", "Personal Care", "450"},
        {"SKU-4002", "Toothpaste 150g", "Personal Care", "175"},
        {"SKU-4003", "Sunscreen SPF50", "Personal Care", "1290"},
        {"SKU-5001", "USB-C Cable 1m", "Electronics", "390"},
        {"SKU-5002", "Power Bank 10000mAh", "Electronics", "1990"},
        {"SKU-5003", "LED Bulb 9W", "Electronics", "260"},
        {"SKU-6001", "Notebook A5", "Stationery", "120"},
        {"SKU-6002", "Ballpoint Pen x10", "Stationery", "200"},
        {"SKU-6003", "Stapler", "Stationery", "340"},
    };
    static final String[] PAY = {"CASH", "CASH", "CARD", "KHQR", "KHQR"};

    public List<Path> generate(YearMonth month, int rowsPerDay, long seed,
                               Path dataDir) {
        Path dir = dataDir.resolve(month.toString());
        List<Path> written = new ArrayList<>();
        try {
            Files.createDirectories(dir);
            for (int b = 0; b < BRANCHES.size(); b++) {
                String branch = BRANCHES.get(b);
                var rnd = new Random(seed * 31 + b);
                int receipt = 0;
                for (int d = 1; d <= month.lengthOfMonth(); d++) {
                    LocalDate date = month.atDay(d);
                    Path file = dir.resolve(branch + "-" + date + ".csv");
                    var lines = new ArrayList<String>(rowsPerDay + 1);
                    lines.add(HEADER);
                    int left = 0;
                    String receiptNo = null, pay = null;
                    for (int r = 0; r < rowsPerDay; r++) {
                        if (left == 0) {
                            left = 1 + rnd.nextInt(5);
                            receiptNo = String.format("%s-%06d",
                                    branch, ++receipt);
                            pay = PAY[rnd.nextInt(PAY.length)];
                        }
                        left--;
                        lines.add(row(rnd, branch, date, receiptNo, pay));
                    }
                    Files.write(file, lines, StandardCharsets.UTF_8);
                    written.add(file);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return written;
    }

<<<<<<< HEAD
    private static String row(Random rnd, String branch, LocalDate date,
                              String receiptNo, String pay) {
        if (rnd.nextInt(10_000) == 0) {
            // roughly one invalid row in 10,000: too few fields
            return branch + "," + date + "," + receiptNo + ",SKU-0000";
=======
    public static void main(String[] args) throws IOException {
        var generator = new SalesDataGenerator();
        if (args.length >= 4) {
            // Lab-03 form: <month> <rowsPerDay> <seed> <dataDir>
            var month = YearMonth.parse(args[0]);
            int rows = generator.generate(month, Integer.parseInt(args[1]),
                    Long.parseLong(args[2]), Path.of(args[3]));
            System.out.printf("%s: %d files, %d rows%n", month,
                    3 * month.lengthOfMonth(), rows);
            return;
        }
        Path dataDir = Path.of(args.length > 0 ? args[0] : "data");
        for (String m : List.of("2026-08", "2026-09")) {
            var month = YearMonth.parse(m);
            int rows = generator.generate(month, 40,
                    202600L + month.getMonthValue(), dataDir);
            System.out.printf("%s: %d files, %d rows%n", month,
                    3 * month.lengthOfMonth(), rows);
>>>>>>> 7042bb78aebbf4aefd564ed60da4f7955ea0826e
        }
        String[] p = CATALOG[rnd.nextInt(CATALOG.length)];
        int qty = 1 + rnd.nextInt(4);
        long cents = Long.parseLong(p[3]);
        long disc = rnd.nextInt(10) == 0 ? cents * qty / 10 : 0;
        return String.join(",", branch, date.toString(), receiptNo, p[0],
                p[1], p[2], String.valueOf(qty), money(cents), money(disc),
                pay);
    }

    private static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }

    public static void main(String[] args) {
        var month = YearMonth.parse(args.length > 0 ? args[0] : "2026-09");
        int rows = args.length > 1 ? Integer.parseInt(args[1]) : 2_000;
        var files = new SalesDataGenerator()
                .generate(month, rows, 42L, Path.of("data"));
        System.out.println("wrote " + files.size() + " files, "
                + (long) files.size() * rows + " rows");
    }
}
