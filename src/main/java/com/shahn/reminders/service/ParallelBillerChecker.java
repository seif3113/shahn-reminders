package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.gateway.BillerGateway;

import java.util.List;

public class ParallelBillerChecker {

    public record BillDecision(Bill bill, BillOutcome outcome) {}

    public record CheckResult(
            List<BillDecision> decisions,
            int checksRun,
            long elapsedMillis
    ) {}

    private final BillerGateway gateway;

    public ParallelBillerChecker(BillerGateway gateway) {
        this.gateway = gateway;
    }

    public CheckResult verifyOpenBills(List<BillDecision> initialDecisions) {
        throw new UnsupportedOperationException("TODO - Track 1 (feat/concurrency-app)");
    }
}
