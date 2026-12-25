package com.shahn.reminders.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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

    private final Repository<Customer, String> customers;
    private final Repository<Payment, String> payments;   // keyed by billId
    private final Clock clock;
    private final Notifier notifier;
    private final BillerGateway gateway;
    private final BillLoader loader;
    private final BillDecider decider;
    private final MessageFormatter formatter;
    private final ParallelBillerChecker checker;

    public ReminderService(Repository<Customer, String> customers, Repository<Payment, String> payments,
                           Clock clock, Notifier notifier, BillerGateway gateway) {
        this.customers = customers;
        this.payments = payments;
        this.clock = clock;
        this.notifier = notifier;
        this.gateway = gateway;
        this.loader = new BillLoader();
        this.decider = new BillDecider(clock);
        this.formatter = new MessageFormatter();
        this.checker = new ParallelBillerChecker(gateway, clock);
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
        return formatter.format(outcome.bill(), outcome, clock).orElseThrow();
    }

    /** Runs the full nightly batch over the loaded bills and returns the NightReport. */
    public NightReport run(List<Bill> bills, int linesRead, List<String> rejectedLines) {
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

        for (ParallelBillerChecker.BillDecision decision : checkResult.decisions()) {
            Bill bill = decision.bill();
            BillOutcome outcome = decision.outcome();

            switch (outcome) {
                case BillOutcome.Paid p -> paid++;
                case BillOutcome.PaidLate pl -> {
                    paidLate++;
                    lateFeesPiastres += pl.lateFeePiastres();
                }
                case BillOutcome.DueSoon ds -> dueSoon++;
                case BillOutcome.Overdue o -> {
                    overdue++;
                    lateFeesPiastres += o.lateFeePiastres();
                }
                case BillOutcome.Skipped s -> skipped++;
                case BillOutcome.NotDue nd -> notDue++;
            }

            Optional<String> text = formatter.format(bill, outcome, clock);
            if (text.isPresent()) {
                Customer customer = customers.findById(bill.customerId()).orElseThrow();
                notifier.send(customer.phone(), text.get());
                remindersSent++;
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
