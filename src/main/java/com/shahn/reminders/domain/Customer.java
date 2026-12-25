package com.shahn.reminders.domain;

/** A Shahn customer. phone is "" when the customer has no phone number on file. */
public record Customer(String customerId, String name, String phone, boolean optedOut) {

    public Customer {
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("customerId must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
    }

    public boolean hasPhone() {
        return phone != null && !phone.isBlank();
    }
}
