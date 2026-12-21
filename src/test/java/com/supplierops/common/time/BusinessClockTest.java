package com.supplierops.common.time;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/**
 * "Oggi" del dominio nel fuso delle date di business, con un orologio fissato dal test.
 *
 * <p>L'istante scelto (23:30 UTC del 31 dicembre) cade in due giorni diversi a seconda del fuso:
 * è il caso che rende visibile la differenza fra il giorno UTC e il giorno di business. Nessun
 * test legge l'ora reale.</p>
 */
class BusinessClockTest {

    private static final Instant NEW_YEAR_EVE_LATE_EVENING = Instant.parse("2026-12-31T23:30:00Z");
    private static final Clock FIXED = Clock.fixed(NEW_YEAR_EVE_LATE_EVENING, ZoneOffset.UTC);

    @Test
    void utcIsTheDefaultAndKeepsTheUtcDay() {
        BusinessClock clock = new BusinessClock(FIXED, "UTC");

        assertThat(clock.today()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(clock.currentYear()).isEqualTo(2026);
        assertThat(clock.zone()).isEqualTo(ZoneId.of("UTC"));
    }

    @Test
    void anotherZoneChangesTodayAndTheYearConsistently() {
        // Kiritimati è UTC+14: alle 23:30 UTC del 31 dicembre lì è già il 1° gennaio.
        BusinessClock kiritimati = new BusinessClock(FIXED, "Pacific/Kiritimati");
        assertThat(kiritimati.today()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(kiritimati.currentYear()).isEqualTo(2027);

        // Los Angeles è UTC-8: lo stesso istante è ancora il pomeriggio del 31 dicembre.
        BusinessClock losAngeles = new BusinessClock(FIXED, "America/Los_Angeles");
        assertThat(losAngeles.today()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(losAngeles.currentYear()).isEqualTo(2026);
    }

    @Test
    void blankZoneFallsBackToUtc() {
        assertThat(new BusinessClock(FIXED, "  ").zone()).isEqualTo(ZoneId.of("UTC"));
        assertThat(new BusinessClock(FIXED, null).today()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    void unknownZoneStopsTheApplicationWithAClearMessage() {
        assertThatThrownBy(() -> new BusinessClock(FIXED, "Europa/Roma"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("supplierops.business-zone")
                .hasMessageContaining("Europa/Roma");
    }
}
