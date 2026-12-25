package com.shahn.reminders.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;

import com.shahn.reminders.App;
import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Biller;
import com.shahn.reminders.gateway.BillerGateway;
import com.shahn.reminders.gateway.FakeBillerGateway;
import com.shahn.reminders.service.ParallelBillerChecker.BillDecision;
import com.shahn.reminders.service.ParallelBillerChecker.CheckResult;

class ParallelBillerCheckerTest {

    private static final LocalDate RUN_DATE = LocalDate.of(2026, 12, 20);
    private static final Clock CLOCK = Clock.fixed(
            RUN_DATE.atStartOfDay(App.CAIRO).toInstant(), App.CAIRO);

    private static Bill bill(String id, Biller biller) {
        return new Bill(id, "C-01", biller, 10_000, RUN_DATE.minusDays(5));
    }

    @Test
    void checksOnlyOverdueAndDueSoonAndConvertsClosedToBranchPaid() {
        Bill paidBill = bill("B-1", Biller.WATER);
        Bill paidLateBill = bill("B-2", Biller.MOBILE);
        Bill skippedBill = bill("B-3", Biller.GAS);
        Bill notDueBill = bill("B-4", Biller.WATER);
        Bill overdueClosed = bill("B-5", Biller.INTERNET);
        Bill dueSoonOpen = bill("B-6", Biller.ELECTRICITY);
        Bill dueSoonClosed = bill("B-7", Biller.GAS);

        List<String> checkedIds = new CopyOnWriteArrayList<>();
        BillerGateway gateway = billId -> {
            checkedIds.add(billId);
            return billId.equals("B-6");
        };

        List<BillDecision> input = List.of(
                new BillDecision(paidBill, new BillOutcome.Paid(paidBill, RUN_DATE.minusDays(1), "APP")),
                new BillDecision(paidLateBill, new BillOutcome.PaidLate(paidLateBill, 1000)),
                new BillDecision(skippedBill, new BillOutcome.Skipped(skippedBill, "opted out")),
                new BillDecision(notDueBill, new BillOutcome.NotDue(notDueBill)),
                new BillDecision(overdueClosed, new BillOutcome.Overdue(overdueClosed, 5, 2500)),
                new BillDecision(dueSoonOpen, new BillOutcome.DueSoon(dueSoonOpen, 1)),
                new BillDecision(dueSoonClosed, new BillOutcome.DueSoon(dueSoonClosed, 0))
        );

        CheckResult result = new ParallelBillerChecker(gateway, CLOCK).verifyOpenBills(input);

        assertEquals(3, result.checksRun());
        assertEquals(3, checkedIds.size());
        assertTrue(checkedIds.containsAll(List.of("B-5", "B-6", "B-7")));

        assertEquals(
                List.of("B-1", "B-2", "B-3", "B-4", "B-5", "B-6", "B-7"),
                result.decisions().stream().map(d -> d.bill().billId()).toList()
        );

        BillOutcome.Paid closedOverdue = assertInstanceOf(BillOutcome.Paid.class, result.decisions().get(4).outcome());
        assertEquals("BRANCH", closedOverdue.channel());
        assertEquals(RUN_DATE, closedOverdue.paidOn());

        assertInstanceOf(BillOutcome.DueSoon.class, result.decisions().get(5).outcome());

        BillOutcome.Paid closedDueSoon = assertInstanceOf(BillOutcome.Paid.class, result.decisions().get(6).outcome());
        assertEquals("BRANCH", closedDueSoon.channel());
        assertEquals(RUN_DATE, closedDueSoon.paidOn());
    }

    @Test
    void preservesOriginalOrderEvenWhenEarlierChecksFinishLast() {
        Map<String, Long> delaysMs = Map.of(
                "B-10", 180L,
                "B-20", 60L,
                "B-30", 10L
        );

        BillerGateway gateway = billId -> {
            try {
                Thread.sleep(delaysMs.getOrDefault(billId, 0L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return true;
        };

        List<BillDecision> input = List.of(
                new BillDecision(bill("B-10", Biller.ELECTRICITY), new BillOutcome.Overdue(bill("B-10", Biller.ELECTRICITY), 2, 3000)),
                new BillDecision(bill("B-20", Biller.GAS), new BillOutcome.DueSoon(bill("B-20", Biller.GAS), 1)),
                new BillDecision(bill("B-30", Biller.MOBILE), new BillOutcome.Overdue(bill("B-30", Biller.MOBILE), 4, 1000))
        );

        CheckResult result = new ParallelBillerChecker(gateway, CLOCK).verifyOpenBills(input);

        assertEquals(List.of("B-10", "B-20", "B-30"),
                result.decisions().stream().map(d -> d.bill().billId()).toList());
        assertEquals(3, result.checksRun());
    }

    @Test
    void nineChecksWithFakeBillerGatewayFinishWellUnderOneSecond() {
        FakeBillerGateway gateway = new FakeBillerGateway(Path.of("data/biller_open.csv"));
        Bill b1014 = bill("B-1014", Biller.INTERNET);
        Bill b1015 = bill("B-1015", Biller.GAS);

        List<BillDecision> input = List.of(
                new BillDecision(bill("B-1001", Biller.ELECTRICITY), new BillOutcome.Overdue(bill("B-1001", Biller.ELECTRICITY), 5, 3000)),
                new BillDecision(bill("B-1002", Biller.WATER), new BillOutcome.Overdue(bill("B-1002", Biller.WATER), 2, 1500)),
                new BillDecision(bill("B-1005", Biller.GAS), new BillOutcome.Overdue(bill("B-1005", Biller.GAS), 3, 2000)),
                new BillDecision(b1014, new BillOutcome.Overdue(b1014, 1, 2500)),
                new BillDecision(bill("B-1009", Biller.INTERNET), new BillOutcome.DueSoon(bill("B-1009", Biller.INTERNET), 0)),
                new BillDecision(bill("B-1010", Biller.MOBILE), new BillOutcome.DueSoon(bill("B-1010", Biller.MOBILE), 1)),
                new BillDecision(bill("B-1011", Biller.ELECTRICITY), new BillOutcome.DueSoon(bill("B-1011", Biller.ELECTRICITY), 2)),
                new BillDecision(bill("B-1012", Biller.WATER), new BillOutcome.DueSoon(bill("B-1012", Biller.WATER), 3)),
                new BillDecision(b1015, new BillOutcome.DueSoon(b1015, 0))
        );

        CheckResult result = new ParallelBillerChecker(gateway, CLOCK).verifyOpenBills(input);

        assertEquals(9, result.checksRun());
        assertEquals(9, gateway.calls());
        assertTrue(result.elapsedMillis() < 1000,
                "Expected < 1000 ms for 9 parallel checks, took " + result.elapsedMillis() + " ms");

        assertEquals(input.stream().map(d -> d.bill().billId()).toList(),
                result.decisions().stream().map(d -> d.bill().billId()).toList());

        BillOutcome.Paid p1014 = assertInstanceOf(BillOutcome.Paid.class, result.decisions().get(3).outcome());
        assertEquals("BRANCH", p1014.channel());
        assertEquals(RUN_DATE, p1014.paidOn());

        BillOutcome.Paid p1015 = assertInstanceOf(BillOutcome.Paid.class, result.decisions().get(8).outcome());
        assertEquals("BRANCH", p1015.channel());
        assertEquals(RUN_DATE, p1015.paidOn());
    }

    @Test
    void emptyInputRunsZeroChecks() {
        BillerGateway gateway = billId -> {
            throw new AssertionError("Gateway should not be called for empty input");
        };

        CheckResult result = new ParallelBillerChecker(gateway, CLOCK).verifyOpenBills(List.of());

        assertTrue(result.decisions().isEmpty());
        assertEquals(0, result.checksRun());
    }
}
