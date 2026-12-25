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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/** Loads customers, payments, and bills from CSV files, recording broken bill lines without stopping the batch. */
public class BillLoader {

    public record LoadResult(
            Repository<Customer, String> customers,
            Repository<Bill, String> bills,
            Repository<Payment, String> payments,
            int linesRead,
            List<String> rejectedLines) {
    }

    public record StreamedBills(
            Repository<Bill, String> bills,
            int linesRead,
            List<String> rejectedLines) {
    }

    public LoadResult load(Path dataDir) {
        Objects.requireNonNull(dataDir, "dataDir must not be null");

        Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);
        Repository<Bill, String> bills = new InMemoryRepository<>(Bill::billId);
        Repository<Payment, String> payments = new InMemoryRepository<>(Payment::billId);
        List<String> rejectedLines = new ArrayList<>();

        try {
            for (CsvFiles.Row row : CsvFiles.read(dataDir.resolve("customers.csv"))) {
                customers.save(new Customer(
                        row.get(0),
                        row.get(1),
                        row.get(2),
                        Boolean.parseBoolean(row.get(3))
                ));
            }

            for (CsvFiles.Row row : CsvFiles.read(dataDir.resolve("payments.csv"))) {
                payments.save(new Payment(
                        row.get(0),
                        LocalDate.parse(row.get(1)),
                        Long.parseLong(row.get(2)),
                        row.get(3)
                ));
            }

            List<CsvFiles.Row> billRows = CsvFiles.read(dataDir.resolve("bills.csv"));
            int linesRead = billRows.size();
            for (CsvFiles.Row row : billRows) {
                parseBillRow(row, bills, rejectedLines);
            }

            return new LoadResult(customers, bills, payments, linesRead, List.copyOf(rejectedLines));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read CSV files from " + dataDir, e);
        }
    }

    /**
     * Stretch: streams bills.csv line by line with {@link Files#lines(Path, java.nio.charset.Charset)}
     * so only one line is held in memory at a time rather than buffering the entire file first.
     */
    public StreamedBills loadBillsStreaming(Path billsFile) {
        Objects.requireNonNull(billsFile, "billsFile must not be null");

        Repository<Bill, String> bills = new InMemoryRepository<>(Bill::billId);
        List<String> rejectedLines = new ArrayList<>();
        AtomicInteger lineNumber = new AtomicInteger(0);
        AtomicInteger linesRead = new AtomicInteger(0);

        try (Stream<String> lines = Files.lines(billsFile, StandardCharsets.UTF_8)) {
            lines.forEach(line -> {
                int currentLine = lineNumber.incrementAndGet();
                if (currentLine == 1 || line.isBlank()) {
                    return;
                }
                linesRead.incrementAndGet();
                List<String> values = Arrays.stream(line.split(",", -1)).map(String::trim).toList();
                parseBillRow(new CsvFiles.Row(currentLine, values), bills, rejectedLines);
            });
            return new StreamedBills(bills, linesRead.get(), List.copyOf(rejectedLines));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to stream bills file " + billsFile, e);
        }
    }

    private void parseBillRow(CsvFiles.Row row, Repository<Bill, String> bills, List<String> rejectedLines) {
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
        } catch (IllegalArgumentException | DateTimeParseException e) {
            rejectedLines.add("bills.csv line " + row.lineNumber() + ": " + e.getMessage());
        }
    }
}
