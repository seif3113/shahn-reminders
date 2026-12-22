package com.shahn.reminders.service;

import java.time.Clock;
import java.time.LocalDate;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;
import com.shahn.reminders.gateway.BillerGateway;
import com.shahn.reminders.notify.Notifier;
import com.shahn.reminders.repo.Repository;

/** The nightly batch. TODO Part 2: decide every bill, send the reminders and build the NightReport. */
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
        this.checker = new ParallelBillerChecker(gateway);
    }

    /** Tonight's date, from the clock. Never call LocalDate.now() without the clock. */
    public LocalDate runDate() {
        return LocalDate.now(clock);
    }

    /** TODO Part 2: the rules in README.md, "Deciding a bill", in that order. */
    public BillOutcome decide(Bill bill) {
        return decider.decide(bill, customers.findById(bill.customerId()), payments.findById(bill.billId()));
    }

    /** TODO Part 2: the text for an outcome that needs a reminder (README.md, "Messages"): a switch with patterns, and text blocks. */
    public String message(BillOutcome outcome) {
        return formatter.format(outcome.bill(), outcome, clock).orElseThrow();
    }
}
