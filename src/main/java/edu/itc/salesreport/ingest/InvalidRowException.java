package edu.itc.salesreport.ingest;

/** A CSV row that cannot be turned into a SaleTransaction. */
public class InvalidRowException extends Exception {
    public InvalidRowException(String message) {
        super(message);
    }
}
