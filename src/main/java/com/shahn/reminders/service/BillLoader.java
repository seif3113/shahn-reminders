package com.shahn.reminders.service;
import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.Biller;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;
import com.shahn.reminders.io.CsvFiles;
import com.shahn.reminders.repo.InMemoryRepository;
import com.shahn.reminders.repo.Repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class BillLoader {

    public record LoadResult(
            Repository<Customer, String> customers,
            Repository<Bill, String> bills,
            Repository<Payment, String> payments,
            int linesRead,
            List<String> rejectedLines) {
    }

    public LoadResult load(Path dataDir) {

        Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);

        Repository<Bill, String> bills = new InMemoryRepository<>(Bill::billId);

        Repository<Payment, String> payments = new InMemoryRepository<>(Payment::billId);

            List<String> rejectedLines = new ArrayList<>();

        try {

            // Customer
            List<CsvFiles.Row> customerRows = CsvFiles.read(dataDir.resolve("customers.csv"));
            for (CsvFiles.Row row : customerRows) {
                Customer customer = new Customer(
                        row.get(0),
                        row.get(1),
                        row.get(2),
                        Boolean.parseBoolean(row.get(3)));

                customers.save(customer);

            }

            // Payments
            List<CsvFiles.Row> paymentRows = CsvFiles.read(dataDir.resolve("payments.csv"));
            for (CsvFiles.Row row : paymentRows) {
                Payment payment = new Payment(
                        row.get(0),
                        LocalDate.parse(row.get(1)),
                        Long.parseLong(row.get(2)),
                        row.get(3));

                payments.save(payment);
            }

            // Bill
            
            List<CsvFiles.Row> billRows =
        CsvFiles.read(dataDir.resolve("bills.csv"));

        int linesRead = billRows.size();

for (CsvFiles.Row row : billRows) {


    try {
        Biller biller = Biller.fromCode(row.get(2))
                .orElseThrow(() -> new IllegalArgumentException(
                        "unknown biller \"" + row.get(2) + "\""));

        Bill bill = new Bill(
                row.get(0),
                row.get(1),
                biller,
                Long.parseLong(row.get(3)),
                LocalDate.parse(row.get(4))
        );

        bills.save(bill);

    } catch (IllegalArgumentException e) {
        rejectedLines.add(
                "bills.csv line " + row.lineNumber() + ": " + e.getMessage()
        );
    }
    
}

    return new LoadResult(customers, bills, payments, linesRead,List.copyOf(rejectedLines) );    
            
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read CSV files", e);
        }

    }
}
