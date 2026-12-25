package com.shahn.reminders.service;

import com.shahn.reminders.notify.ConsoleNotifier;
import com.shahn.reminders.notify.Notifier;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class NightReportTest {

    @Test
    void printMatchesSelfCheckLinesExactly() {
        List<String> rejectedLines = List.of(
                "bills.csv line 14: unknown biller \"ELECTRICTY\"",
                "bills.csv line 23: amount must be more than 0"
        );

        NightReport report = new NightReport(
                LocalDate.of(2026, 12, 20),
                26,
                rejectedLines,
                7,
                3,
                4,
                3,
                3,
                4,
                7,
                12500L,
                Duration.ofMillis(245)
        );

        String expected = """
                Shahn night report · 2026-12-20
                Lines read: 26 · Rejected lines: 2
                Paid 7 · Paid late 3 · Due soon 4 · Overdue 3 · Skipped 3 · Not due 4
                Reminders sent: 7 · Late fees: 125.00 EGP
                Biller checks took 245 ms""";

        assertEquals(expected, report.print());
    }

    @Test
    void rejectedLinesArePreservedWithExactLineNumbers() {
        List<String> rejectedLines = List.of(
                "bills.csv line 14: unknown biller \"ELECTRICTY\"",
                "bills.csv line 23: amount must be more than 0"
        );

        NightReport report = new NightReport(
                LocalDate.of(2026, 12, 20),
                26,
                rejectedLines,
                7, 3, 4, 3, 3, 4,
                7,
                12500L,
                Duration.ofMillis(180)
        );

        assertEquals(2, report.rejectedLines().size());
        assertEquals("bills.csv line 14: unknown biller \"ELECTRICTY\"", report.rejectedLines().get(0));
        assertEquals("bills.csv line 23: amount must be more than 0", report.rejectedLines().get(1));
    }

    @Test
    void egpFormatsPiastresWithExactTwoDecimalPlaces() {
        assertEquals("125.00", NightReport.egp(12500L));
        assertEquals("30.00", NightReport.egp(3000L));
        assertEquals("415.05", NightReport.egp(41505L));
        assertEquals("0.00", NightReport.egp(0L));
    }

    @Test
    void notifierWorksWithCapturingLambdaAndConsoleNotifier() {
        List<String> sent = new ArrayList<>();
        Notifier capturingNotifier = (phone, text) -> sent.add(text);

        capturingNotifier.send("01143941265","Reminder 1");
        capturingNotifier.send("01143941265","Reminder 2");

        assertEquals(List.of("Reminder 1", "Reminder 2"), sent);
        assertInstanceOf(Notifier.class, new ConsoleNotifier());
    }
}
