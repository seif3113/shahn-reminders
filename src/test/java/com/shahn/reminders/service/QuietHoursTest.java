package com.shahn.reminders.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuietHoursTest {
    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private boolean quietAt(int hour, int minute) {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 20, hour, minute).atZone(CAIRO).toInstant(), CAIRO);
        return new QuietHours(clock).isQuiet();
    }

    @Test
    void quietFromTenAtNightUntilEightInTheMorning() {
        assertEquals(false, quietAt(21, 59));
        assertEquals(true, quietAt(22, 0));
        assertEquals(true, quietAt(0, 0));
        assertEquals(true, quietAt(7, 59));
        assertEquals(false, quietAt(8, 0));
    }
}