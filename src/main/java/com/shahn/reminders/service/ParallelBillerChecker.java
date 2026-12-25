package com.shahn.reminders.service;

import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.gateway.BillerGateway;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Checks whether remindable bills are still open using virtual threads, preserving input bill order. */
public class ParallelBillerChecker {

    private static final String BRANCH_CHANNEL = "BRANCH";

    public record BillDecision(Bill bill, BillOutcome outcome) {}

    public record CheckResult(
            List<BillDecision> decisions,
            int checksRun,
            long elapsedMillis
    ) {}

    private final BillerGateway gateway;
    private final Clock clock;

    public ParallelBillerChecker(BillerGateway gateway, Clock clock) {
        this.gateway = Objects.requireNonNull(gateway, "gateway must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public CheckResult verifyOpenBills(List<BillDecision> initialDecisions) {
        Objects.requireNonNull(initialDecisions, "initialDecisions must not be null");
        LocalDate paidOn = LocalDate.now(clock);
        List<Future<Boolean>> futures = new ArrayList<>(initialDecisions.size());
        int checksRun = 0;

        long startNanos = System.nanoTime();
        List<BillDecision> resolved = new ArrayList<>(initialDecisions.size());

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (BillDecision decision : initialDecisions) {
                if (needsReminder(decision.outcome())) {
                    checksRun++;
                    String billId = decision.bill().billId();
                    futures.add(executor.submit(() -> gateway.isStillOpen(billId)));
                } else {
                    futures.add(null);
                }
            }

            for (int i = 0; i < initialDecisions.size(); i++) {
                BillDecision decision = initialDecisions.get(i);
                Future<Boolean> future = futures.get(i);
                if (future == null) {
                    resolved.add(decision);
                    continue;
                }

                boolean stillOpen = awaitResult(future);
                if (stillOpen) {
                    resolved.add(decision);
                } else {
                    resolved.add(new BillDecision(
                            decision.bill(),
                            new BillOutcome.Paid(decision.bill(), paidOn, BRANCH_CHANNEL)
                    ));
                }
            }
        }

        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
        return new CheckResult(List.copyOf(resolved), checksRun, elapsedMillis);
    }

    private boolean needsReminder(BillOutcome outcome) {
        return switch (outcome) {
            case BillOutcome.Overdue(var bill, long daysLate, long lateFeePiastres) -> true;
            case BillOutcome.DueSoon(var bill, long daysLeft) -> true;
            case BillOutcome.Paid(var bill, var paidOn, var channel) -> false;
            case BillOutcome.PaidLate(var bill, long lateFeePiastres) -> false;
            case BillOutcome.Skipped(var bill, var reason) -> false;
            case BillOutcome.NotDue(var bill) -> false;
        };
    }

    private boolean awaitResult(Future<Boolean> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while checking biller status", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Biller check failed", cause);
        }
    }
}
