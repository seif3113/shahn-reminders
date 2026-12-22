package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;
import com.shahn.reminders.repo.Repository;

import java.nio.file.Path;
import java.util.List;

public class BillLoader {

    public record LoadResult(
            Repository<Customer, String> customers,
            Repository<Bill, String> bills,
            Repository<Payment, String> payments,
            int linesRead,
            List<String> rejectedLines
    ) {}

    public LoadResult load(Path dataDir) {
        throw new UnsupportedOperationException("TODO - Track 3 (feat/repo-loader)");
    }
}
