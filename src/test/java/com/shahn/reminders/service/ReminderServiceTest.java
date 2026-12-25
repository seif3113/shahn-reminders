package com.shahn.reminders.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.shahn.reminders.App;
import com.shahn.reminders.domain.Bill;
import com.shahn.reminders.domain.BillOutcome;
import com.shahn.reminders.domain.Biller;
import com.shahn.reminders.domain.Customer;
import com.shahn.reminders.domain.Payment;
import com.shahn.reminders.gateway.FakeBillerGateway;
import com.shahn.reminders.notify.Notifier;
import com.shahn.reminders.repo.InMemoryRepository;
import com.shahn.reminders.repo.Repository;

/**
 * Track 6 (Test Lead): end-to-end tests of the reminder rules.
 * Every test uses the same fixed Clock (Sunday 2026-12-20, Cairo) and a Notifier lambda that records messages.
 * TEST_PLAN.md maps every rule to the test that proves it.
 */
class ReminderServiceTest {

    private static final Clock CLOCK = Clock.fixed(
            LocalDate.of(2026, 12, 20).atStartOfDay(App.CAIRO).toInstant(), App.CAIRO);
    private static final Path DATA = Path.of("data");

    private final List<String> sent = new ArrayList<>();
    private final Notifier recorder = (phone, text) -> sent.add(text);

    // ---------------------------------------------------------------- helpers

    private FakeBillerGateway gateway() {
        return new FakeBillerGateway(DATA.resolve("biller_open.csv"));
    }

    private ReminderService serviceFor(BillLoader.LoadResult data) {
        return new ReminderService(data.customers(), data.payments(), CLOCK, recorder, gateway());
    }

    /** Decides one bill of the real data/ files, by its id. */
    private BillOutcome decideFromData(String billId) {
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        Bill bill = data.bills().findById(billId).orElseThrow();
        return serviceFor(data).decide(bill);
    }

    /** A customer with a phone who never opted out, and NO payment: only the dates decide. */
    private BillOutcome decideUnpaidInternetBillDueOn(LocalDate dueDate) {
        Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);
        customers.save(new Customer("C-99", "Test Customer", "01000000199", false));
        Repository<Payment, String> payments = new InMemoryRepository<>(Payment::billId);
        ReminderService service = new ReminderService(customers, payments, CLOCK, recorder, gateway());
        // INTERNET has 0 grace days, so the fee date is exactly the due date.
        return service.decide(new Bill("B-TEST", "C-99", Biller.INTERNET, 10_000, dueDate));
    }

    /** A paid bill: only the grace days of the biller decide between Paid and PaidLate. */
    private BillOutcome decidePaidBill(Biller biller, LocalDate dueDate, LocalDate paidOn) {
        Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);
        customers.save(new Customer("C-99", "Test Customer", "01000000199", false));
        Repository<Payment, String> payments = new InMemoryRepository<>(Payment::billId);
        payments.save(new Payment("B-TEST", paidOn, 10_000, "APP"));
        ReminderService service = new ReminderService(customers, payments, CLOCK, recorder, gateway());
        return service.decide(new Bill("B-TEST", "C-99", biller, 10_000, dueDate));
    }

    // ---------------------------------------------------------------- the six outcomes

    @Test
    void paidBillIsPaid() {
        Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);
        Repository<Payment, String> payments = new InMemoryRepository<>(Payment::billId);
        customers.save(new Customer("C-02", "Aya Samir", "01000000102", false));
        payments.save(new Payment("B-1003", LocalDate.of(2026, 12, 14), 8750, "APP"));
        ReminderService service = new ReminderService(customers, payments, CLOCK, recorder, gateway());
        Bill bill = new Bill("B-1003", "C-02", Biller.WATER, 8750, LocalDate.of(2026, 12, 10));

        BillOutcome outcome = service.decide(bill);

        assertInstanceOf(BillOutcome.Paid.class, outcome);
    }

    @Test
    void paidAfterTheFeeDateIsPaidLateWithTheBillersFee() {
        // B-1004: MOBILE (0 grace days), due 12-18, paid 12-19.
        BillOutcome outcome = decideFromData("B-1004");

        BillOutcome.PaidLate paidLate = assertInstanceOf(BillOutcome.PaidLate.class, outcome);
        assertEquals(1000, paidLate.lateFeePiastres());
    }

    @Test
    void skippedWhenTheCustomerOptedOut() {
        // B-1007: customer C-04 opted out, no payment.
        BillOutcome.Skipped skipped = assertInstanceOf(BillOutcome.Skipped.class, decideFromData("B-1007"));
        assertEquals("opted out", skipped.reason());
    }

    @Test
    void skippedWhenTheCustomerHasNoPhone() {
        // B-1008: customer C-05 has no phone.
        BillOutcome.Skipped skipped = assertInstanceOf(BillOutcome.Skipped.class, decideFromData("B-1008"));
        assertEquals("no phone", skipped.reason());
    }

    @Test
    void skippedWhenTheCustomerIsUnknown() {
        // B-1023: customer C-11 is not in customers.csv.
        BillOutcome.Skipped skipped = assertInstanceOf(BillOutcome.Skipped.class, decideFromData("B-1023"));
        assertEquals("unknown customer", skipped.reason());
    }

    @Test
    void overdueBillHasDaysLateSinceTheDueDateAndTheFee() {
        // B-1001 (Mostafa): ELECTRICITY due 12-15, fee date 12-18, tonight 12-20.
        BillOutcome.Overdue overdue = assertInstanceOf(BillOutcome.Overdue.class, decideFromData("B-1001"));
        assertEquals(5, overdue.daysLate());
        assertEquals(3000, overdue.lateFeePiastres());
    }

    @Test
    void dueSoonWithZeroDaysLeftWhenTheFeeDateIsExactlyTonight() {
        // B-1009: INTERNET due 12-20, 0 grace days.
        BillOutcome.DueSoon dueSoon = assertInstanceOf(BillOutcome.DueSoon.class, decideFromData("B-1009"));
        assertEquals(0, dueSoon.daysLeft());
    }

    @Test
    void notDueWhenTheFeeDateIsFarAway() {
        // B-1013: WATER due 12-28, fee date 01-02.
        assertInstanceOf(BillOutcome.NotDue.class, decideFromData("B-1013"));
    }

    // ---------------------------------------------------------------- rule order and date boundaries

    @Test
    void aPaymentIsCheckedBeforeTheOptOut() {
        // B-1020: customer C-04 opted out, but paid on time. Rule 1 must win over rule 3.
        assertInstanceOf(BillOutcome.Paid.class, decideFromData("B-1020"));
    }

    @Test
    void feeDateThreeDaysAwayIsStillDueSoon() {
        BillOutcome.DueSoon dueSoon = assertInstanceOf(BillOutcome.DueSoon.class,
                decideUnpaidInternetBillDueOn(LocalDate.of(2026, 12, 23)));   // tonight + 3
        assertEquals(3, dueSoon.daysLeft());
    }

    @Test
    void feeDateFourDaysAwayIsNotDue() {
        assertInstanceOf(BillOutcome.NotDue.class,
                decideUnpaidInternetBillDueOn(LocalDate.of(2026, 12, 24)));   // tonight + 4
    }

    @Test
    void feeDateYesterdayIsOverdueByOneDay() {
        BillOutcome.Overdue overdue = assertInstanceOf(BillOutcome.Overdue.class,
                decideUnpaidInternetBillDueOn(LocalDate.of(2026, 12, 19)));   // tonight - 1
        assertEquals(1, overdue.daysLate());
    }

    @Test
    void everyBillerHonoursItsOwnGraceDaysAndLateFee() {
        // Expected values are written here on purpose (README table), not read from the Biller enum.
        Map<Biller, Integer> graceDays = Map.of(Biller.ELECTRICITY, 3, Biller.WATER, 5, Biller.GAS, 3,
                Biller.INTERNET, 0, Biller.MOBILE, 0);
        Map<Biller, Long> lateFees = Map.of(Biller.ELECTRICITY, 3000L, Biller.WATER, 1500L, Biller.GAS, 2000L,
                Biller.INTERNET, 2500L, Biller.MOBILE, 1000L);
        LocalDate due = LocalDate.of(2026, 12, 1);

        for (Biller biller : Biller.values()) {
            LocalDate feeDate = due.plusDays(graceDays.get(biller));

            BillOutcome onTheFeeDate = decidePaidBill(biller, due, feeDate);
            BillOutcome oneDayAfter = decidePaidBill(biller, due, feeDate.plusDays(1));

            assertEquals("Paid", onTheFeeDate.getClass().getSimpleName(), biller + " paid on its fee date");
            BillOutcome.PaidLate paidLate = assertInstanceOf(BillOutcome.PaidLate.class, oneDayAfter);
            long expectedFee = lateFees.get(biller);
            assertEquals(expectedFee, paidLate.lateFeePiastres(), biller + " late fee");
        }
    }

    // ---------------------------------------------------------------- loading and the whole data set

    @Test
    void brokenBillLinesAreRejectedWithTheirLineNumbersAndTheBatchGoesOn() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);

        assertEquals(26, data.linesRead());
        assertEquals(List.of(
                "bills.csv line 14: unknown biller \"ELECTRICTY\"",
                "bills.csv line 23: amount must be more than 0"), data.rejectedLines());
        assertEquals(24, data.bills().size());   // the other 24 lines were still loaded
    }

    @Test
    void everyLoadedBillEndsInTheExpectedOutcomeAndTheLateFeesAdd() {
        // Rules only (before the biller checks of Part 4): B-1014 is still Overdue and B-1015 is still DueSoon.
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        ReminderService service = serviceFor(data);

        Map<String, Integer> counts = new java.util.TreeMap<>();
        long lateFees = 0;
        for (Bill bill : data.bills().findAll()) {
            BillOutcome outcome = service.decide(bill);
            counts.merge(outcome.getClass().getSimpleName(), 1, Integer::sum);
            if (outcome instanceof BillOutcome.PaidLate paidLate) {
                lateFees += paidLate.lateFeePiastres();
            }
            if (outcome instanceof BillOutcome.Overdue overdue) {
                lateFees += overdue.lateFeePiastres();
            }
        }

        assertEquals(Map.of("Paid", 5, "PaidLate", 3, "DueSoon", 5, "Overdue", 4, "Skipped", 3, "NotDue", 4), counts);
        assertEquals(15_000, lateFees);   // 150.00 EGP here; 125.00 once B-1014 (25.00) becomes Paid
    }

    // ---------------------------------------------------------------- the two message templates (Track 5)

    @Test
    void overdueMessageForMostafaIsExact() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        ReminderService service = serviceFor(data);
        BillOutcome outcome = service.decide(data.bills().findById("B-1001").orElseThrow());

        String text = service.message(outcome);

        assertEquals("Shahn: your Electricity bill B-1001 of 415.00 EGP is 5 days late.\n"
                + "A late fee of 30.00 EGP applies. Pay in the Shahn app today.", text.strip());
    }

    @Test
    void dueSoonMessageSaysDueToday() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        ReminderService service = serviceFor(data);
        BillOutcome outcome = service.decide(data.bills().findById("B-1009").orElseThrow());

        String text = service.message(outcome);

        assertEquals("Shahn: your Internet bill B-1009 of 300.00 EGP is due today.\n"
                + "Pay by 2026-12-20 to avoid a 25.00 EGP late fee.", text.strip());
    }

    // ---------------------------------------------------------------- Part 4: parallel biller checks (Track 1)

    private ParallelBillerChecker.CheckResult runBillerChecks() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        ReminderService service = serviceFor(data);
        List<ParallelBillerChecker.BillDecision> decisions = new ArrayList<>();
        for (Bill bill : data.bills().findAll()) {
            decisions.add(new ParallelBillerChecker.BillDecision(bill, service.decide(bill)));
        }
        return new ParallelBillerChecker(gateway(), CLOCK).verifyOpenBills(decisions);
    }

    @Test
    void nineBillerChecksTurnTheTwoBranchPaymentsIntoPaid() {
        ParallelBillerChecker.CheckResult result = runBillerChecks();

        assertEquals(9, result.checksRun());   // 4 Overdue + 5 DueSoon
        for (String billId : List.of("B-1014", "B-1015")) {
            BillOutcome outcome = result.decisions().stream()
                    .filter(d -> d.bill().billId().equals(billId))
                    .findFirst().orElseThrow().outcome();
            BillOutcome.Paid paid = assertInstanceOf(BillOutcome.Paid.class, outcome);
            assertEquals("BRANCH", paid.channel());
            assertEquals(LocalDate.of(2026, 12, 20), paid.paidOn());
        }
    }

    @Test
    void parallelChecksKeepTheBillOrderAndFinishWellUnderASecond() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        List<String> idsInOrder = data.bills().findAll().stream().map(Bill::billId).toList();

        ParallelBillerChecker.CheckResult result = runBillerChecks();

        assertEquals(idsInOrder, result.decisions().stream().map(d -> d.bill().billId()).toList());
        assertTrue(result.elapsedMillis() < 1000, "took " + result.elapsedMillis() + " ms (one by one: ~1800 ms)");
    }

    // ---------------------------------------------------------------- full batch & stretch integration

    @Test
    void fullNightReportOnRealDataMatchesSelfChecksLineByLine() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        FakeBillerGateway gateway = gateway();
        ReminderService service = new ReminderService(data.customers(), data.payments(), CLOCK, recorder, gateway);

        NightReport report = service.run(data.bills().findAll(), data.linesRead(), data.rejectedLines());

        assertEquals(9, gateway.calls());
        assertEquals(LocalDate.of(2026, 12, 20), service.runDate());
        assertTrue(report.billerCheckTime().toMillis() < 1000,
                "Expected biller checks < 1000 ms, took " + report.billerCheckTime().toMillis() + " ms");

        String expected = """
                Shahn night report · 2026-12-20
                Lines read: 26 · Rejected lines: 2
                Paid 7 · Paid late 3 · Due soon 4 · Overdue 3 · Skipped 3 · Not due 4
                Reminders sent: 7 · Late fees: 125.00 EGP
                Biller checks took %d ms""".formatted(report.billerCheckTime().toMillis());
        assertEquals(expected, report.print());

        assertEquals(List.of(
                "bills.csv line 14: unknown biller \"ELECTRICTY\"",
                "bills.csv line 23: amount must be more than 0"), report.rejectedLines());

        String formatted = App.formatReport(report);
        assertTrue(formatted.contains("Rejected lines:"));
        assertTrue(formatted.contains("bills.csv line 14: unknown biller \"ELECTRICTY\""));
        assertTrue(formatted.contains("bills.csv line 23: amount must be more than 0"));

        assertEquals(7, sent.size());
        assertTrue(sent.contains("""
                Shahn: your Electricity bill B-1001 of 415.00 EGP is 5 days late.
                A late fee of 30.00 EGP applies. Pay in the Shahn app today."""));
        assertTrue(sent.contains("""
                Shahn: your Internet bill B-1009 of 300.00 EGP is due today.
                Pay by 2026-12-20 to avoid a 25.00 EGP late fee."""));
        assertFalse(sent.stream().anyMatch(msg -> msg.contains("B-1014") || msg.contains("B-1015")));
        assertFalse(sent.stream().anyMatch(msg -> msg.contains("B-1007") || msg.contains("B-1008") || msg.contains("B-1023")));
    }

    @Test
    void quietHoursDefersRemindersForMorningAndSendsOutsideQuietHours() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);

        Clock nightClock = Clock.fixed(
                LocalDateTime.of(2026, 12, 20, 23, 30).atZone(App.CAIRO).toInstant(), App.CAIRO);
        List<String> nightSent = new ArrayList<>();
        ReminderService nightService = new ReminderService(
                data.customers(), data.payments(), nightClock, (phone, text) -> nightSent.add(text), gateway(), true);
        NightReport nightReport = nightService.run(data.bills().findAll(), data.linesRead(), data.rejectedLines());

        assertEquals(0, nightReport.remindersSent());
        assertTrue(nightSent.isEmpty());
        assertEquals(7, nightService.deferredReminders().size());

        Clock morningClock = Clock.fixed(
                LocalDateTime.of(2026, 12, 20, 9, 0).atZone(App.CAIRO).toInstant(), App.CAIRO);
        List<String> morningSent = new ArrayList<>();
        ReminderService morningService = new ReminderService(
                data.customers(), data.payments(), morningClock, (phone, text) -> morningSent.add(text), gateway(), true);
        NightReport morningReport = morningService.run(data.bills().findAll(), data.linesRead(), data.rejectedLines());

        assertEquals(7, morningReport.remindersSent());
        assertEquals(7, morningSent.size());
        assertTrue(morningService.deferredReminders().isEmpty());
    }

    @Test
    void messageRejectsNonRemindableOutcome() {
        BillLoader.LoadResult data = new BillLoader().load(DATA);
        ReminderService service = serviceFor(data);
        BillOutcome paid = service.decide(data.bills().findById("B-1003").orElseThrow());

        assertThrows(IllegalArgumentException.class, () -> service.message(paid));
    }
}
