package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Biller;
import com.shahn.reminders.domain.Customer;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MessageFormatterTest
{
    private static final Clock FIXED_CLOCK = Clock.fixed(
            LocalDate.of(2026, 12, 20).atStartOfDay(ZoneId.of("Africa/Cairo")).toInstant(),
            ZoneId.of("Africa/Cairo")
    );
    private final MessageFormatter messageFormatter = new MessageFormatter();

    @Test
    void overDueBillTest(){
        Customer customer= new Customer("1","Mostafa","01143941265",false);
        Bill bill= new Bill("B-1001",customer.customerId(), Biller.ELECTRICITY,41500,LocalDate.of(2026,12,15));
        BillOutcome outcome = new BillOutcome.Overdue(bill, 5, 3000);
        String expected = """
            Shahn: your Electricity bill B-1001 of 415.00 EGP is 5 days late.
            A late fee of 30.00 EGP applies. Pay in the Shahn app today.""";

        assertEquals(Optional.of(expected), messageFormatter.format(bill, outcome, FIXED_CLOCK));
    }

    @Test
    void dueSoonZeroDaysLeftTest() {
        Bill bill = new Bill("B-1009", "C-06", Biller.INTERNET, 30000, LocalDate.of(2026, 12, 20));
        BillOutcome outcome = new BillOutcome.DueSoon(bill, 0);
        String expected = """
                Shahn: your Internet bill B-1009 of 300.00 EGP is due today.
                Pay by 2026-12-20 to avoid a 25.00 EGP late fee.""";

        assertEquals(Optional.of(expected), messageFormatter.format(bill, outcome, FIXED_CLOCK));
    }

    @Test
    void dueSoonMultipleDaysLeftTest() {
        Bill bill = new Bill(
                "B-1010",
                "C-003",
                Biller.WATER,
                12550,
                LocalDate.of(2026, 12, 17)
        );
        BillOutcome outcome = new BillOutcome.DueSoon(bill, 2);

        String expected = """
            Shahn: your Water bill B-1010 of 125.50 EGP is due in 2 days.
            Pay by 2026-12-22 to avoid a 15.00 EGP late fee.""";

        assertEquals(Optional.of(expected), messageFormatter.format(bill, outcome, FIXED_CLOCK));
    }


    @Test
    void paidReturnsEmptyTest() {
        Bill bill = new Bill(
                "B-1010",
                "C-003",
                Biller.WATER,
                12550,
                LocalDate.of(2026, 12, 22)
        );
        BillOutcome outcome = new BillOutcome.Paid(bill,LocalDate.of(2026,12,25),"App");

        assertEquals(Optional.empty(), messageFormatter.format(bill, outcome, FIXED_CLOCK));
    }

    @Test
    void paidLateReturnsEmptyTest() {
        Bill bill = new Bill(
                "B-1010",
                "C-003",
                Biller.WATER,
                12550,
                LocalDate.of(2026, 12, 22)
        );        BillOutcome outcome = new BillOutcome.PaidLate(bill, 3000);

        assertEquals(Optional.empty(), messageFormatter.format(bill, outcome, FIXED_CLOCK));
    }

    @Test
    void skippedReturnsEmptyTest() {
        Bill bill = new Bill(
                "B-1010",
                "C-003",
                Biller.WATER,
                12550,
                LocalDate.of(2026, 12, 22)
        );        BillOutcome outcome = new BillOutcome.Skipped(bill, "Opted out");

        assertEquals(Optional.empty(), messageFormatter.format(bill, outcome, FIXED_CLOCK));
    }

    @Test
    void notDueReturnsEmptyTest() {
        Bill bill = new Bill(
                "B-1010",
                "C-003",
                Biller.WATER,
                12550,
                LocalDate.of(2026, 12, 22)
        );        BillOutcome outcome = new BillOutcome.NotDue(bill);

        assertEquals(Optional.empty(), messageFormatter.format(bill, outcome, FIXED_CLOCK));
    }

}
