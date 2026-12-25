package com.shahn.reminders;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import com.shahn.reminders.gateway.BillerGateway;
import com.shahn.reminders.gateway.FakeBillerGateway;
import com.shahn.reminders.notify.ConsoleNotifier;
import com.shahn.reminders.service.BillLoader;
import com.shahn.reminders.service.NightReport;
import com.shahn.reminders.service.ReminderService;

/**
 * Shahn's nightly reminder batch.
 * Run it from IntelliJ, or in a terminal: mvn -q compile exec:java
 * Optional arguments: the data folder (default "data") and the run date (default 2026-12-20).
 */
public class App {
    public static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    public static void main(String[] args) throws Exception {
        Path data = Path.of(args.length > 0 ? args[0] : "data");
        LocalDate runDate = args.length > 1 ? LocalDate.parse(args[1]) : LocalDate.of(2026, 12, 20);
        Clock clock = Clock.fixed(runDate.atStartOfDay(CAIRO).toInstant(), CAIRO);
        System.out.println("Shahn night batch · data folder " + data.toAbsolutePath() + " · run date " + LocalDate.now(clock));

        BillLoader.LoadResult loaded = new BillLoader().load(data);
        BillerGateway gateway = new FakeBillerGateway(data.resolve("biller_open.csv"));
        ReminderService service = new ReminderService(
                loaded.customers(),
                loaded.payments(),
                clock,
                new ConsoleNotifier(),
                gateway
        );

        NightReport report = service.run(loaded.bills().findAll(), loaded.linesRead(), loaded.rejectedLines());
        String reportText = formatReport(report);
        System.out.println(reportText);
        Files.writeString(Path.of("night-report.txt"), reportText + System.lineSeparator());
    }

    /** Formats the night report followed by any rejected bill lines for display and file output. */
    public static String formatReport(NightReport report) {
        StringBuilder reportBuilder = new StringBuilder(report.print());
        if (!report.rejectedLines().isEmpty()) {
            reportBuilder.append(System.lineSeparator()).append("Rejected lines:");
            for (String line : report.rejectedLines()) {
                reportBuilder.append(System.lineSeparator()).append("  ").append(line);
            }
        }
        return reportBuilder.toString();
    }
}
