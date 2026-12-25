package com.shahn.reminders.domain;

import java.time.LocalDate;

/** A payment for one bill. channel is APP or BRANCH. */
public record Payment(String billId, LocalDate paidOn, long amountPiastres, String channel) {

    public Payment {
        if (billId == null || billId.isBlank()) {
            throw new IllegalArgumentException("billId must not be blank");
        }
        if (paidOn == null) {
            throw new IllegalArgumentException("paidOn must not be null");
        }
        if (amountPiastres <= 0) {
            throw new IllegalArgumentException("amount must be more than 0");
        }
        if (channel == null || channel.isBlank()) {
            throw new IllegalArgumentException("channel must not be blank");
        }
    }
}
