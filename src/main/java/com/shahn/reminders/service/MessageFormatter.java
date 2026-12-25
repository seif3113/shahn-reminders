package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

import static com.shahn.reminders.service.NightReport.egp;

public class MessageFormatter {

    public Optional<String> format(Bill bill, BillOutcome outcome, Clock clock) {
        return switch (outcome) {
            case BillOutcome.DueSoon dueSoon -> {
                String dueWhen = dueSoon.daysLeft() == 0
                        ? "today"
                        : (dueSoon.daysLeft() == 1 ? "in 1 day" : "in " + dueSoon.daysLeft() + " days");   // FIX 2
                LocalDate feeDate = bill.dueDate().plusDays(bill.biller().graceDays());                   // FIX 1

                String message = """
                        Shahn: your %s bill %s of %s EGP is due %s.
                        Pay by %s to avoid a %s EGP late fee.""".formatted(
                        bill.biller().displayName(),
                        bill.billId(),
                        egp(bill.amountPiastres()),
                        dueWhen,
                        feeDate,                                                                          // FIX 1
                        egp(bill.biller().lateFeePiastres())
                );
                yield Optional.of(message);
            }
            case BillOutcome.Overdue overDue -> {
                String message = """
                        Shahn: your %s bill %s of %s EGP is %d days late.
                        A late fee of %s EGP applies. Pay in the Shahn app today.""".formatted(
                        bill.biller().displayName(),
                        bill.billId(),
                        egp(bill.amountPiastres()),
                        overDue.daysLate(),
                        egp(overDue.lateFeePiastres())
                );
                yield Optional.of(message);
            }
            case BillOutcome.Paid paid -> Optional.empty();
            case BillOutcome.PaidLate paidLate -> Optional.empty();
            case BillOutcome.Skipped skipped -> Optional.empty();
            case BillOutcome.NotDue notDue -> Optional.empty();
        };
    }
}