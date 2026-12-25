package com.shahn.reminders.service;

import com.shahn.reminders.App;

import java.time.Clock;
import java.time.LocalTime;
import java.util.Objects;

/** Stretch rule: quiet hours run from 22:00 until 08:00 Cairo time. */
public class QuietHours {
    private static final LocalTime START = LocalTime.of(22, 0);
    private static final LocalTime END = LocalTime.of(8, 0);

    private final Clock clock;

    public QuietHours(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public boolean isQuiet() {
        LocalTime now = LocalTime.now(clock.withZone(App.CAIRO));
        return !now.isBefore(START) || now.isBefore(END);
    }
}
