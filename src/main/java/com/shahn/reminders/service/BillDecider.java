package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;

import java.time.Clock;
import java.util.Optional;

public class BillDecider {

    private final Clock clock;

    public BillDecider(Clock clock) {
        this.clock = clock;
    }

    public BillOutcome decide(Bill bill, Optional<Customer> customer, Optional<Payment> payment) {
        throw new UnsupportedOperationException("TODO - Track 4 (feat/decision-rules)");
    }
}
