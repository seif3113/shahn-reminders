package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;

import java.time.Clock;
import java.util.Optional;

public class MessageFormatter {

    public Optional<String> format(Bill bill, BillOutcome outcome, Clock clock) {
        throw new UnsupportedOperationException("TODO - Track 5 (feat/messages-report)");
    }
}
