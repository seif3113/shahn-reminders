package com.shahn.reminders.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class BillerTest {

    @Test
    void fromCodeTrimsAndIgnoresCase() {
        assertEquals(Optional.of(Biller.ELECTRICITY), Biller.fromCode("electricity"));
        assertEquals(Optional.of(Biller.WATER), Biller.fromCode("  Water  "));
        assertEquals(Optional.of(Biller.GAS), Biller.fromCode("GAS"));
        assertEquals(Optional.of(Biller.INTERNET), Biller.fromCode("internet"));
        assertEquals(Optional.of(Biller.MOBILE), Biller.fromCode(" Mobile "));
    }

    @Test
    void fromCodeReturnsEmptyForUnknownNullOrBlankValues() {
        assertEquals(Optional.empty(), Biller.fromCode("ELECTRICTY"));
        assertEquals(Optional.empty(), Biller.fromCode(null));
        assertEquals(Optional.empty(), Biller.fromCode(""));
        assertEquals(Optional.empty(), Biller.fromCode("   "));
    }

    @Test
    void allBillersExposeExpectedDisplayNameGraceDaysAndLateFee() {
        assertEquals("Electricity", Biller.ELECTRICITY.displayName());
        assertEquals(3, Biller.ELECTRICITY.graceDays());
        assertEquals(3000L, Biller.ELECTRICITY.lateFeePiastres());

        assertEquals("Water", Biller.WATER.displayName());
        assertEquals(5, Biller.WATER.graceDays());
        assertEquals(1500L, Biller.WATER.lateFeePiastres());

        assertEquals("Gas", Biller.GAS.displayName());
        assertEquals(3, Biller.GAS.graceDays());
        assertEquals(2000L, Biller.GAS.lateFeePiastres());

        assertEquals("Internet", Biller.INTERNET.displayName());
        assertEquals(0, Biller.INTERNET.graceDays());
        assertEquals(2500L, Biller.INTERNET.lateFeePiastres());

        assertEquals("Mobile", Biller.MOBILE.displayName());
        assertEquals(0, Biller.MOBILE.graceDays());
        assertEquals(1000L, Biller.MOBILE.lateFeePiastres());
    }
}
