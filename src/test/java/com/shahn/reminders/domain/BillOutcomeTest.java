package com.shahn.reminders.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class BillOutcomeTest {

    private static final LocalDate DUE_DATE = LocalDate.of(2026, 12, 15);
    private static final LocalDate PAID_ON = LocalDate.of(2026, 12, 14);
    private static final Bill BILL = new Bill("B-1001", "C-01", Biller.ELECTRICITY, 41500L, DUE_DATE);

    @Test
    void allSixOutcomesInstantiateAndPreserveFields() {
        var paid = new BillOutcome.Paid(BILL, PAID_ON, "BRANCH");
        assertEquals(BILL, paid.bill());
        assertEquals(PAID_ON, paid.paidOn());
        assertEquals("BRANCH", paid.channel());

        var paidLate = new BillOutcome.PaidLate(BILL, 3000L);
        assertEquals(BILL, paidLate.bill());
        assertEquals(3000L, paidLate.lateFeePiastres());

        var skipped = new BillOutcome.Skipped(BILL, "customer opted out");
        assertEquals(BILL, skipped.bill());
        assertEquals("customer opted out", skipped.reason());

        var overdue = new BillOutcome.Overdue(BILL, 5L, 3000L);
        assertEquals(BILL, overdue.bill());
        assertEquals(5L, overdue.daysLate());
        assertEquals(3000L, overdue.lateFeePiastres());

        var dueSoon = new BillOutcome.DueSoon(BILL, 0L);
        assertEquals(BILL, dueSoon.bill());
        assertEquals(0L, dueSoon.daysLeft());

        var notDue = new BillOutcome.NotDue(BILL);
        assertEquals(BILL, notDue.bill());
    }

    @Test
    void outcomeCompactConstructorsRejectInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Paid(null, PAID_ON, "APP"));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Paid(BILL, null, "APP"));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Paid(BILL, PAID_ON, "  "));

        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.PaidLate(null, 1000L));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.PaidLate(BILL, -1L));

        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Skipped(null, "no phone"));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Skipped(BILL, ""));

        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Overdue(null, 2L, 3000L));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Overdue(BILL, 0L, 3000L));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Overdue(BILL, -3L, 3000L));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.Overdue(BILL, 2L, -100L));

        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.DueSoon(null, 1L));
        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.DueSoon(BILL, -1L));

        assertThrows(IllegalArgumentException.class, () -> new BillOutcome.NotDue(null));
    }

    @Test
    void paymentValidatesFieldsAndPreservesValidValues() {
        Payment payment = new Payment("B-1003", PAID_ON, 8750L, "APP");
        assertEquals("B-1003", payment.billId());
        assertEquals(PAID_ON, payment.paidOn());
        assertEquals(8750L, payment.amountPiastres());
        assertEquals("APP", payment.channel());

        assertThrows(IllegalArgumentException.class, () -> new Payment(" ", PAID_ON, 8750L, "APP"));
        assertThrows(IllegalArgumentException.class, () -> new Payment("B-1003", null, 8750L, "APP"));
        assertThrows(IllegalArgumentException.class, () -> new Payment("B-1003", PAID_ON, 0L, "APP"));
        assertThrows(IllegalArgumentException.class, () -> new Payment("B-1003", PAID_ON, -500L, "APP"));
        assertThrows(IllegalArgumentException.class, () -> new Payment("B-1003", PAID_ON, 8750L, ""));
    }

    @Test
    void customerHasPhoneHandlesNullAndBlankSafely() {
        assertTrue(new Customer("C-01", "Mostafa Adel", "01000000101", false).hasPhone());
        assertFalse(new Customer("C-05", "Omar Fathy", "", false).hasPhone());
        assertFalse(new Customer("C-05", "Omar Fathy", "   ", false).hasPhone());
        assertFalse(new Customer("C-05", "Omar Fathy", null, false).hasPhone());

        assertThrows(IllegalArgumentException.class, () -> new Customer(" ", "Mostafa Adel", "01000000101", false));
        assertThrows(IllegalArgumentException.class, () -> new Customer("C-01", "", "01000000101", false));
    }
}
