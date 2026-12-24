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
        public Paid {
            if (bill == null) {
                throw new IllegalArgumentException("bill must not be null");
            }
            if (paidOn == null) {
                throw new IllegalArgumentException("paidOn must not be null");
            }
            if (channel == null || channel.isBlank()) {
                throw new IllegalArgumentException("channel must not be blank");
            }
        }
    }

    record PaidLate(Bill bill, long lateFeePiastres) implements BillOutcome {
        public PaidLate {
            if (bill == null) {
                throw new IllegalArgumentException("bill must not be null");
            }
            if (lateFeePiastres < 0) {
                throw new IllegalArgumentException("lateFeePiastres must not be negative");
            }
        }
    }

    record Skipped(Bill bill, String reason) implements BillOutcome {
        public Skipped {
            if (bill == null) {
                throw new IllegalArgumentException("bill must not be null");
            }
            if (reason == null || reason.isBlank()) {
                throw new IllegalArgumentException("reason must not be blank");
            }
        }
    }

    record Overdue(Bill bill, long daysLate, long lateFeePiastres) implements BillOutcome {
        public Overdue {
            if (bill == null) {
                throw new IllegalArgumentException("bill must not be null");
            }
            if (daysLate <= 0) {
                throw new IllegalArgumentException("daysLate must be more than 0");
            }
            if (lateFeePiastres < 0) {
                throw new IllegalArgumentException("lateFeePiastres must not be negative");
            }
        }
    }

    record DueSoon(Bill bill, long daysLeft) implements BillOutcome {
        public DueSoon {
            if (bill == null) {
                throw new IllegalArgumentException("bill must not be null");
            }
            if (daysLeft < 0) {
                throw new IllegalArgumentException("daysLeft must not be negative");
            }
        }
    }

    record NotDue(Bill bill) implements BillOutcome {
        public NotDue {
            if (bill == null) {
                throw new IllegalArgumentException("bill must not be null");
            }
        }
    }
}
