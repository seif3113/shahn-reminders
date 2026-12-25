package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Biller;
import com.shahn.reminders.domain.Customer;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessageFormatterTest {

    private final MessageFormatter messageFormatter = new MessageFormatter();

    @Test
    void overDueBillTest() {
        Customer customer = new Customer("C-01", "Mostafa Adel", "01000000101", false);
        Bill bill = new Bill("B-1001", customer.customerId(), Biller.ELECTRICITY, 41500, LocalDate.of(2026, 12, 15));
        BillOutcome outcome = new BillOutcome.Overdue(bill, 5, 3000);
        String expected = """
                Shahn: your Electricity bill B-1001 of 415.00 EGP is 5 days late.
                A late fee of 30.00 EGP applies. Pay in the Shahn app today.""";

        assertEquals(Optional.of(expected), messageFormatter.format(outcome));
    }

    @Test
    void dueSoonZeroDaysLeftTest() {
        Bill bill = new Bill("B-1009", "C-06", Biller.INTERNET, 30000, LocalDate.of(2026, 12, 20));
        BillOutcome outcome = new BillOutcome.DueSoon(bill, 0);
        String expected = """
                Shahn: your Internet bill B-1009 of 300.00 EGP is due today.
                Pay by 2026-12-20 to avoid a 25.00 EGP late fee.""";

        assertEquals(Optional.of(expected), messageFormatter.format(outcome));
    }

    @Test
    void dueSoonOneDayLeftUsesSingularDay() {
        Bill bill = new Bill("B-1002", "C-01", Biller.INTERNET, 30000, LocalDate.of(2026, 12, 21));
        BillOutcome outcome = new BillOutcome.DueSoon(bill, 1);
        String expected = """
                Shahn: your Internet bill B-1002 of 300.00 EGP is due in 1 day.
                Pay by 2026-12-21 to avoid a 25.00 EGP late fee.""";

        assertEquals(Optional.of(expected), messageFormatter.format(outcome));
    }

    @Test
    void dueSoonMultipleDaysLeftTest() {
        Bill bill = new Bill("B-1010", "C-003", Biller.WATER, 12550, LocalDate.of(2026, 12, 17));
        BillOutcome outcome = new BillOutcome.DueSoon(bill, 2);
        String expected = """
                Shahn: your Water bill B-1010 of 125.50 EGP is due in 2 days.
                Pay by 2026-12-22 to avoid a 15.00 EGP late fee.""";

        assertEquals(Optional.of(expected), messageFormatter.format(outcome));
    }

    @Test
    void paidReturnsEmptyTest() {
        Bill bill = new Bill("B-1010", "C-003", Biller.WATER, 12550, LocalDate.of(2026, 12, 22));
        BillOutcome outcome = new BillOutcome.Paid(bill, LocalDate.of(2026, 12, 25), "APP");

        assertEquals(Optional.empty(), messageFormatter.format(outcome));
    }

    @Test
    void paidLateReturnsEmptyTest() {
        Bill bill = new Bill("B-1010", "C-003", Biller.WATER, 12550, LocalDate.of(2026, 12, 22));
        BillOutcome outcome = new BillOutcome.PaidLate(bill, 3000);

        assertEquals(Optional.empty(), messageFormatter.format(outcome));
    }

    @Test
    void skippedReturnsEmptyTest() {
        Bill bill = new Bill("B-1010", "C-003", Biller.WATER, 12550, LocalDate.of(2026, 12, 22));
        BillOutcome outcome = new BillOutcome.Skipped(bill, "opted out");

        assertEquals(Optional.empty(), messageFormatter.format(outcome));
    }

    @Test
    void notDueReturnsEmptyTest() {
        Bill bill = new Bill("B-1010", "C-003", Biller.WATER, 12550, LocalDate.of(2026, 12, 22));
        BillOutcome outcome = new BillOutcome.NotDue(bill);

        assertEquals(Optional.empty(), messageFormatter.format(outcome));
    }
}

