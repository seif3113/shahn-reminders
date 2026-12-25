package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import static com.shahn.reminders.service.NightReport.egp;

/** Formats customer SMS messages from sealed {@link BillOutcome} records using an exhaustive switch and text blocks. */
public class MessageFormatter {

    public Optional<String> format(BillOutcome outcome) {
        Objects.requireNonNull(outcome, "outcome must not be null");
        return switch (outcome) {
            case BillOutcome.DueSoon(Bill bill, long daysLeft) -> {
                String dueWhen = daysLeft == 0
                        ? "today"
                        : (daysLeft == 1 ? "in 1 day" : "in " + daysLeft + " days");
                LocalDate feeDate = bill.dueDate().plusDays(bill.biller().graceDays());

                String message = """
                        Shahn: your %s bill %s of %s EGP is due %s.
                        Pay by %s to avoid a %s EGP late fee.""".formatted(
                        bill.biller().displayName(),
                        bill.billId(),
                        egp(bill.amountPiastres()),
                        dueWhen,
                        feeDate,
                        egp(bill.biller().lateFeePiastres())
                );
                yield Optional.of(message);
            }
            case BillOutcome.Overdue(Bill bill, long daysLate, long lateFeePiastres) -> {
                String message = """
                        Shahn: your %s bill %s of %s EGP is %d days late.
                        A late fee of %s EGP applies. Pay in the Shahn app today.""".formatted(
                        bill.biller().displayName(),
                        bill.billId(),
                        egp(bill.amountPiastres()),
                        daysLate,
                        egp(lateFeePiastres)
                );
                yield Optional.of(message);
            }
            case BillOutcome.Paid(var bill, var paidOn, var channel) -> Optional.empty();
            case BillOutcome.PaidLate(var bill, long lateFeePiastres) -> Optional.empty();
            case BillOutcome.Skipped(var bill, var reason) -> Optional.empty();
            case BillOutcome.NotDue(var bill) -> Optional.empty();
        };
    }
}
