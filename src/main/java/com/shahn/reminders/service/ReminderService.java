package com.shahn.reminders.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;
import com.shahn.reminders.gateway.BillerGateway;
import com.shahn.reminders.notify.Notifier;
import com.shahn.reminders.repo.Repository;

/** The nightly batch: decide every bill, verify open bills in parallel, send reminders, and build the NightReport. */
public class ReminderService {

    /** A reminder held back until quiet hours end. */
    public record DeferredReminder(String billId, String phone, String text) {}

    private final Repository<Customer, String> customers;
    private final Repository<Payment, String> payments;   // keyed by billId
    private final Clock clock;
    private final Notifier notifier;
    private final BillDecider decider;
    private final MessageFormatter formatter;
    private final ParallelBillerChecker checker;
    private final QuietHours quietHours;
    private final boolean deferDuringQuietHours;
    private final List<DeferredReminder> deferredReminders = new ArrayList<>();

    public ReminderService(Repository<Customer, String> customers, Repository<Payment, String> payments,
                           Clock clock, Notifier notifier, BillerGateway gateway) {
        this(customers, payments, clock, notifier, gateway, false);
    }

    public ReminderService(Repository<Customer, String> customers, Repository<Payment, String> payments,
                           Clock clock, Notifier notifier, BillerGateway gateway, boolean deferDuringQuietHours) {
        this.customers = Objects.requireNonNull(customers, "customers must not be null");
        this.payments = Objects.requireNonNull(payments, "payments must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.notifier = Objects.requireNonNull(notifier, "notifier must not be null");
        Objects.requireNonNull(gateway, "gateway must not be null");
        this.decider = new BillDecider(clock);
        this.formatter = new MessageFormatter();
        this.checker = new ParallelBillerChecker(gateway, clock);
        this.quietHours = new QuietHours(clock);
        this.deferDuringQuietHours = deferDuringQuietHours;
    }

    /** Tonight's date, from the clock. Never call LocalDate.now() without the clock. */
    public LocalDate runDate() {
        return LocalDate.now(clock);
    }

    /** Decides a single bill using the 6 rules in order. */
    public BillOutcome decide(Bill bill) {
        return decider.decide(bill, customers.findById(bill.customerId()), payments.findById(bill.billId()));
    }

    /** Formats the reminder text for an outcome that needs a reminder. */
    public String message(BillOutcome outcome) {
        return formatter.format(outcome)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No reminder message for outcome: " + outcome.getClass().getSimpleName()));
    }

    /** Reminders deferred for morning delivery when quiet-hours mode is enabled. */
    public List<DeferredReminder> deferredReminders() {
        return List.copyOf(deferredReminders);
    }

    /** Runs the full nightly batch over the loaded bills and returns the NightReport. */
    public NightReport run(List<Bill> bills, int linesRead, List<String> rejectedLines) {
        Objects.requireNonNull(bills, "bills must not be null");
        Objects.requireNonNull(rejectedLines, "rejectedLines must not be null");

        deferredReminders.clear();
        List<ParallelBillerChecker.BillDecision> initialDecisions = new ArrayList<>(bills.size());
        for (Bill bill : bills) {
            initialDecisions.add(new ParallelBillerChecker.BillDecision(bill, decide(bill)));
        }

        ParallelBillerChecker.CheckResult checkResult = checker.verifyOpenBills(initialDecisions);

        int paid = 0;
        int paidLate = 0;
        int dueSoon = 0;
        int overdue = 0;
        int skipped = 0;
        int notDue = 0;
        int remindersSent = 0;
        long lateFeesPiastres = 0;
        boolean holdForMorning = deferDuringQuietHours && quietHours.isQuiet();

        for (ParallelBillerChecker.BillDecision decision : checkResult.decisions()) {
            Bill bill = decision.bill();
            BillOutcome outcome = decision.outcome();

            switch (outcome) {
                case BillOutcome.Paid(var b, var paidOn, var channel) -> paid++;
                case BillOutcome.PaidLate(var b, long fee) -> {
                    paidLate++;
                    lateFeesPiastres += fee;
                }
                case BillOutcome.DueSoon(var b, long daysLeft) -> dueSoon++;
                case BillOutcome.Overdue(var b, long daysLate, long fee) -> {
                    overdue++;
                    lateFeesPiastres += fee;
                }
                case BillOutcome.Skipped(var b, var reason) -> skipped++;
                case BillOutcome.NotDue(var b) -> notDue++;
            }

            Optional<String> text = formatter.format(outcome);
            if (text.isPresent()) {
                Customer customer = customers.findById(bill.customerId())
                        .orElseThrow(() -> new IllegalStateException(
                                "Customer missing for remindable bill " + bill.billId()));
                if (holdForMorning) {
                    deferredReminders.add(new DeferredReminder(bill.billId(), customer.phone(), text.get()));
                } else {
                    notifier.send(customer.phone(), text.get());
                    remindersSent++;
                }
            }
        }

        return new NightReport(
                runDate(),
                linesRead,
                List.copyOf(rejectedLines),
                paid,
                paidLate,
                dueSoon,
                overdue,
                skipped,
                notDue,
                remindersSent,
                lateFeesPiastres,
                Duration.ofMillis(checkResult.elapsedMillis())
        );
    }
}
