
package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;
import com.shahn.reminders.repo.Repository;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BillLoaderTest {

    @Test
    void shouldLoadDataAndRejectInvalidBills() {
        BillLoader loader = new BillLoader();

        BillLoader.LoadResult result = loader.load(Path.of("data"));

        assertEquals(10, result.customers().size());
        assertEquals(8, result.payments().size());

        assertEquals(26, result.linesRead());
        assertEquals(24, result.bills().size());
        assertEquals(2, result.rejectedLines().size());

        assertTrue(result.rejectedLines().stream()
                .anyMatch(line -> line.contains("line 14")));

        assertTrue(result.rejectedLines().stream()
                .anyMatch(line -> line.contains("line 23")));
    }
}