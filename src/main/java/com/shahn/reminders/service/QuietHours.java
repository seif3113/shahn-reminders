package com.shahn.reminders.service;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;

public class QuietHours {
    private static final LocalTime START = LocalTime.of(22, 0);
    private static final LocalTime END = LocalTime.of(8, 0);
    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private final Clock clock;

    public QuietHours(Clock clock) {
        this.clock = clock;
    }

    public boolean isQuiet() {
        LocalTime now = LocalTime.now(clock.withZone(CAIRO));
        return !now.isBefore(START) || now.isBefore(END);
    }
}