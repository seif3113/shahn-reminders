package com.shahn.reminders.service;

import com.shahn.reminders.App;
import com.shahn.reminders.domain.*;
import com.shahn.reminders.gateway.FakeBillerGateway;
import com.shahn.reminders.notify.Notifier;
import com.shahn.reminders.repo.InMemoryRepository;
import com.shahn.reminders.repo.Repository;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/*
 * TODO Part 3: at least 10 tests, each with a fixed Clock (Clock.fixed(...)) and a Notifier lambda that records
 * the messages in a list instead of printing them. README.md, "Tests", lists the cases every team must cover.
 */
class ReminderServiceTest {

    private static final Clock CLOCK = Clock.fixed(LocalDate.of(2026, 12, 20).atStartOfDay(App.CAIRO).toInstant(), App.CAIRO);
    private final List<String> sent = new ArrayList<>();
    private final Notifier recorder = ((phone, text) -> sent.add(text));
    Bill bill = new Bill("B-1003", "C-02", Biller.WATER, 8750, LocalDate.of(2026, 12, 10));

    Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);
    Repository<Payment, String> payments = new InMemoryRepository<>(Payment::billId);


    @Test
    void paidBillIsPaid() {
        customers.save(new Customer("C-02", "Aya Samir", "01000000102", false));
        payments.save( new Payment( "B-1003", LocalDate.of( 2026, 12, 14 ) ,8750 ,"APP" ));

        FakeBillerGateway gateway = new FakeBillerGateway(Path.of("data/biller_open.csv"));

        ReminderService service = new ReminderService(customers, payments, CLOCK, recorder, gateway);

        BillOutcome outcome = service.decide(bill);
        assertInstanceOf(BillOutcome.Paid.class, outcome);

    }




}
