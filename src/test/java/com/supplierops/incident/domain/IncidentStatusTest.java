package com.supplierops.incident.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Ciclo di vita della contestazione.
 *
 * <p>Si apre e si chiude, e la chiusura è definitiva: due stati positivi (risolta, respinta) e
 * nessuna riapertura. Il test fissa la regola che rende la chiusura una decisione, non una modifica
 * di campo.</p>
 */
class IncidentStatusTest {

    @Test
    void anOpenIncidentCanBeResolvedOrRejected() {
        assertThat(IncidentStatus.OPEN.canTransitionTo(IncidentStatus.RESOLVED)).isTrue();
        assertThat(IncidentStatus.OPEN.canTransitionTo(IncidentStatus.REJECTED)).isTrue();
    }

    @Test
    void closedIncidentsStayClosed() {
        for (IncidentStatus target : IncidentStatus.values()) {
            assertThat(IncidentStatus.RESOLVED.canTransitionTo(target))
                    .as("RESOLVED -> %s", target)
                    .isFalse();
            assertThat(IncidentStatus.REJECTED.canTransitionTo(target))
                    .as("REJECTED -> %s", target)
                    .isFalse();
        }
    }

    @Test
    void aClosedIncidentCannotReopen() {
        assertThat(IncidentStatus.RESOLVED.canTransitionTo(IncidentStatus.OPEN)).isFalse();
        assertThat(IncidentStatus.REJECTED.canTransitionTo(IncidentStatus.OPEN)).isFalse();
    }
}
