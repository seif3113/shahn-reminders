package com.shahn.reminders.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class BillTest {

    private static final LocalDate DUE_DATE = LocalDate.of(2026, 12, 20);

    @Test
    void createsValidBillIncludingMinimumPositiveAmount() {
        Bill bill = new Bill("B-1001", "C-01", Biller.ELECTRICITY, 1L, DUE_DATE);

        assertEquals("B-1001", bill.billId());
        assertEquals("C-01", bill.customerId());
        assertEquals(Biller.ELECTRICITY, bill.biller());
        assertEquals(1L, bill.amountPiastres());
        assertEquals(DUE_DATE, bill.dueDate());
    }

    @Test
    void rejectsZeroAndNegativeAmountsWithExpectedMessage() {
        IllegalArgumentException zero = assertThrows(
                IllegalArgumentException.class,
                () -> new Bill("B-1026", "C-07", Biller.MOBILE, 0L, DUE_DATE)
        );
        assertEquals("amount must be more than 0", zero.getMessage());

        IllegalArgumentException negative = assertThrows(
                IllegalArgumentException.class,
                () -> new Bill("B-1026", "C-07", Biller.MOBILE, -5000L, DUE_DATE)
        );
        assertEquals("amount must be more than 0", negative.getMessage());
    }

    @Test
    void rejectsNullOrBlankIdentifiersAndNullRequiredFields() {
        assertThrows(IllegalArgumentException.class,
                () -> new Bill(null, "C-01", Biller.GAS, 1000L, DUE_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> new Bill("   ", "C-01", Biller.GAS, 1000L, DUE_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> new Bill("B-1", null, Biller.GAS, 1000L, DUE_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> new Bill("B-1", "", Biller.GAS, 1000L, DUE_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> new Bill("B-1", "C-01", null, 1000L, DUE_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> new Bill("B-1", "C-01", Biller.GAS, 1000L, null));
    }
}
