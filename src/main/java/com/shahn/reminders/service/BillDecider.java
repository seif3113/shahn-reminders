package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/** Decides each bill's outcome by applying the six Shahn business rules in order using an injected {@link Clock}. */
public class BillDecider {

    private static final int DUE_SOON_DAYS = 3;

    private final Clock clock;

    public BillDecider(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public BillOutcome decide(Bill bill, Optional<Customer> customer, Optional<Payment> payment) {
        Objects.requireNonNull(bill, "bill must not be null");
        Objects.requireNonNull(customer, "customer must not be null");
        Objects.requireNonNull(payment, "payment must not be null");

        LocalDate today = LocalDate.now(clock);
        LocalDate feeDate = bill.dueDate().plusDays(bill.biller().graceDays());
        long lateFee = bill.biller().lateFeePiastres();

        if (payment.isPresent()) {
            Payment p = payment.get();
            return p.paidOn().isAfter(feeDate)
                    ? new BillOutcome.PaidLate(bill, lateFee)
                    : new BillOutcome.Paid(bill, p.paidOn(), p.channel());
        }
        if (customer.isEmpty()) {
            return new BillOutcome.Skipped(bill, "unknown customer");
        }
        Customer c = customer.get();
        if (c.optedOut()) {
            return new BillOutcome.Skipped(bill, "opted out");
        }
        if (!c.hasPhone()) {
            return new BillOutcome.Skipped(bill, "no phone");
        }
        if (today.isAfter(feeDate)) {
            return new BillOutcome.Overdue(bill, ChronoUnit.DAYS.between(bill.dueDate(), today), lateFee);
        }
        long daysLeft = ChronoUnit.DAYS.between(today, feeDate);
        return daysLeft <= DUE_SOON_DAYS
                ? new BillOutcome.DueSoon(bill, daysLeft)
                : new BillOutcome.NotDue(bill);
    }
}
