package com.shahn.reminders.service;

import com.shahn.reminders.domain.*;
import com.shahn.reminders.domain.BillOutcome.*;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BillDeciderTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);
    private final BillDecider decider = new BillDecider(
            Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneId.of("Africa/Cairo")));
    private final Customer ok = new Customer("C-01", "Test", "01000000101", false);
    private final Customer optedOut = new Customer("C-04", "Test", "01000000104", true);

    private Bill bill(Biller biller, LocalDate due) {
        return new Bill("B-1", "C-01", biller, 10000, due);
    }

    private BillOutcome unpaid(Bill b) {
        return decider.decide(b, Optional.of(ok), Optional.empty());
    }

    private BillOutcome paid(Bill b, LocalDate paidOn, Customer customer) {
        return decider.decide(b, Optional.of(customer),
                Optional.of(new Payment("B-1", paidOn, 10000, "APP")));
    }

    @Test
    void paidOnFeeDateWinsOverOptOut() {
        Bill b = bill(Biller.INTERNET, TODAY.minusDays(1));
        assertEquals(new Paid(b, TODAY.minusDays(1), "APP"), paid(b, TODAY.minusDays(1), optedOut));
    }

    @Test
    void paidAfterFeeDateIsPaidLate() {
        Bill b = bill(Biller.INTERNET, TODAY.minusDays(1));
        assertEquals(new PaidLate(b, 2500), paid(b, TODAY, ok));
    }

    @Test
    void skipsUnknownOptedOutAndNoPhone() {
        Bill b = bill(Biller.WATER, TODAY);
        Customer noPhone = new Customer("C-05", "Test", "", false);
        assertEquals(new Skipped(b, "unknown customer"), decider.decide(b, Optional.empty(), Optional.empty()));
        assertEquals(new Skipped(b, "opted out"), decider.decide(b, Optional.of(optedOut), Optional.empty()));
        assertEquals(new Skipped(b, "no phone"), decider.decide(b, Optional.of(noPhone), Optional.empty()));
    }

    @Test
    void overdueCountsDaysFromDueDate() {
        Bill b = bill(Biller.ELECTRICITY, TODAY.minusDays(5));
        assertEquals(new Overdue(b, 5, 3000), unpaid(b));
    }

    @Test
    void dueSoonAndNotDueBoundaries() {
        Bill today = bill(Biller.INTERNET, TODAY);
        Bill inThree = bill(Biller.INTERNET, TODAY.plusDays(3));
        Bill inFour = bill(Biller.INTERNET, TODAY.plusDays(4));
        assertEquals(new DueSoon(today, 0), unpaid(today));
        assertEquals(new DueSoon(inThree, 3), unpaid(inThree));
        assertEquals(new NotDue(inFour), unpaid(inFour));
    }

    @Test
    void everyBillerUsesItsGraceDaysAndLateFee() {
        assertGraceAndFee(Biller.ELECTRICITY, 3, 3000);
        assertGraceAndFee(Biller.WATER, 5, 1500);
        assertGraceAndFee(Biller.GAS, 3, 2000);
        assertGraceAndFee(Biller.INTERNET, 0, 2500);
        assertGraceAndFee(Biller.MOBILE, 0, 1000);
    }

    private void assertGraceAndFee(Biller biller, int graceDays, long fee) {
        Bill lastDay = bill(biller, TODAY.minusDays(graceDays));
        assertEquals(new DueSoon(lastDay, 0), unpaid(lastDay), biller.name());

        Bill late = bill(biller, TODAY.minusDays(graceDays + 1));
        assertEquals(new Overdue(late, graceDays + 1, fee), unpaid(late), biller.name());
    }

    @Test
    void dayAfterFeeDateIsOverdue() {
        Bill b = bill(Biller.ELECTRICITY, TODAY.minusDays(4));
        assertEquals(new Overdue(b, 4, 3000), unpaid(b));
    }

    @Test
    void b1001IsFiveDaysOverdue() {
        Bill b = bill(Biller.ELECTRICITY, LocalDate.of(2026, 12, 15));
        assertEquals(new Overdue(b, 5, 3000), unpaid(b));
    }

    @Test
    void b1009IsDueTonight() {
        Bill b = bill(Biller.INTERNET, LocalDate.of(2026, 12, 20));
        assertEquals(new DueSoon(b, 0), unpaid(b));
    }

    @Test
    void b1020PaidWinsOverOptOut() {
        Bill b = bill(Biller.INTERNET, LocalDate.of(2026, 12, 19));
        LocalDate paidOn = LocalDate.of(2026, 12, 19);
        assertEquals(new Paid(b, paidOn, "APP"), paid(b, paidOn, optedOut));
    }
}