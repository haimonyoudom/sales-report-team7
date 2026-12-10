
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

public class SalesDataGenerator {

    private static final String[] BRANCHES = {"BKK", "SR", "PP"};
    private static final String[] PAY = {"CASH", "CARD", "QR"};

    private static final String[][] CATALOG = {
            {"SKU-0001", "Rice", "Food", "250"},
            {"SKU-0002", "Water", "Drink", "100"},
            {"SKU-0003", "Coffee", "Drink", "350"},
            {"SKU-0004", "Soap", "PersonalCare", "200"}
    };

    public int generate(YearMonth month, int rowsPerDay,
                        long seed, Path dataDir) {
        Random rnd = new Random(seed);
        List<Path> written = new ArrayList<>();

        try {
            Files.createDirectories(dataDir);

            for (String branch : BRANCHES) {
                Path file = dataDir.resolve(
                        branch + "-" + month + ".csv");

                List<String> lines = new ArrayList<>();
                lines.add("branch,date,receiptNo,sku,name,category,qty,unitPrice,discount,payment");

                int receipt = 0;

                for (int day = 1; day <= month.lengthOfMonth(); day++) {
                    LocalDate date = month.atDay(day);

                    for (int i = 0; i < rowsPerDay; i++) {
                        String receiptNo = String.format(
                                "%s-%s-%05d",
                                branch, date, ++receipt);

                        String pay = PAY[rnd.nextInt(PAY.length)];

                        lines.add(row(rnd, branch, date, receiptNo, pay));
                    }
                }

                Files.write(file, lines, StandardCharsets.UTF_8);
                written.add(file);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        return written.size() * rowsPerDay * month.lengthOfMonth();
    }

    private static String row(Random rnd, String branch,
                              LocalDate date, String receiptNo,
                              String pay) {
        String[] product = CATALOG[rnd.nextInt(CATALOG.length)];

        int qty = 1 + rnd.nextInt(4);
        long cents = Long.parseLong(product[3]);
        long discount = rnd.nextInt(10) == 0
                ? cents * qty / 10 : 0;

        return String.join(",",
                branch,
                date.toString(),
                receiptNo,
                product[0],
                product[1],
                product[2],
                String.valueOf(qty),
                money(cents),
                money(discount),
                pay);
    }

    private static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }

    public static void main(String[] args) throws IOException {
        var generator = new SalesDataGenerator();

        if (args.length >= 4) {
            var month = YearMonth.parse(args[0]);

            int rows = generator.generate(
                    month,
                    Integer.parseInt(args[1]),
                    Long.parseLong(args[2]),
                    Path.of(args[3]));

            System.out.printf("%s: %d rows%n", month, rows);
            return;
        }

        Path dataDir = Path.of(args.length > 0 ? args[0] : "data");

        for (String m : List.of("2026-08", "2026-09")) {
            var month = YearMonth.parse(m);

            int rows = generator.generate(
                    month, 40,
                    202600L + month.getMonthValue(),
                    dataDir);

            System.out.printf("%s: %d rows%n", month, rows);
        }
    }
}
