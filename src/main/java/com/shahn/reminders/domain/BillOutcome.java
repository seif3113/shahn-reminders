package com.shahn.reminders.domain;

import java.time.LocalDate;

/**
 * How a bill ends tonight.
 */
public sealed interface BillOutcome permits
        BillOutcome.Paid,
        BillOutcome.PaidLate,
        BillOutcome.Skipped,
        BillOutcome.Overdue,
        BillOutcome.DueSoon,
        BillOutcome.NotDue {

    Bill bill();

    record Paid(Bill bill, LocalDate paidOn, String channel) implements BillOutcome {
    }

    record PaidLate(Bill bill, long lateFeePiastres) implements BillOutcome {
    }

    record Skipped(Bill bill, String reason) implements BillOutcome {
    }

    record Overdue(Bill bill, long daysLate, long lateFeePiastres) implements BillOutcome {
    }

    record DueSoon(Bill bill, long daysLeft) implements BillOutcome {
    }

    record NotDue(Bill bill) implements BillOutcome {
    }
}
