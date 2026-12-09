package com.supplierops.rfq.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.supplierops.common.error.InvalidStateTransitionException;
import com.supplierops.common.error.RfqNotEditableException;
import com.supplierops.common.error.RfqNotSendableException;

/**
 * Unit test del documento richiesta di offerta: macchina a stati e precondizioni dell'invio.
 *
 * <p>Sono regole pure — nessun database, nessun contesto Spring — e valgono per ogni percorso che
 * cambia stato, quindi si provano una volta qui invece che in ogni test API.</p>
 */
class RfqStatusTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);
    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");

    private static Rfq draft(LocalDate dueDate) {
        return new Rfq("RFQ-2026-000042", "Viti e bulloni", dueDate);
    }

    @Test
    void transitionTableMatchesTheDomainRules() {
        assertThat(RfqStatus.DRAFT.canTransitionTo(RfqStatus.SENT)).isTrue();
        assertThat(RfqStatus.DRAFT.canTransitionTo(RfqStatus.CANCELLED)).isTrue();
        assertThat(RfqStatus.DRAFT.canTransitionTo(RfqStatus.CLOSED)).isFalse();
        assertThat(RfqStatus.DRAFT.canTransitionTo(RfqStatus.AWARDED)).isFalse();

        assertThat(RfqStatus.SENT.canTransitionTo(RfqStatus.CLOSED)).isTrue();
        assertThat(RfqStatus.SENT.canTransitionTo(RfqStatus.CANCELLED)).isTrue();
        assertThat(RfqStatus.SENT.canTransitionTo(RfqStatus.AWARDED)).isTrue();
        assertThat(RfqStatus.SENT.canTransitionTo(RfqStatus.DRAFT)).isFalse();

        assertThat(RfqStatus.CLOSED.canTransitionTo(RfqStatus.AWARDED)).isTrue();
        assertThat(RfqStatus.CLOSED.canTransitionTo(RfqStatus.CANCELLED)).isTrue();
        assertThat(RfqStatus.CLOSED.canTransitionTo(RfqStatus.SENT)).isFalse();

        assertThat(RfqStatus.CANCELLED.isTerminal()).isTrue();
        assertThat(RfqStatus.AWARDED.isTerminal()).isTrue();
        assertThat(RfqStatus.DRAFT.isTerminal()).isFalse();
        assertThat(RfqStatus.SENT.isTerminal()).isFalse();
    }

    @Test
    void sendRequiresAFutureOrTodayDueDate() {
        Rfq withoutDueDate = draft(null);
        Rfq overdue = draft(TODAY.minusDays(1));

        assertThatThrownBy(() -> withoutDueDate.send(TODAY, NOW))
                .isInstanceOf(RfqNotSendableException.class)
                .hasMessageContaining("scadenza");
        assertThatThrownBy(() -> overdue.send(TODAY, NOW))
                .isInstanceOf(RfqNotSendableException.class)
                .hasMessageContaining("già passata");
        assertThat(withoutDueDate.getStatus()).isEqualTo(RfqStatus.DRAFT);
        assertThat(overdue.getStatus()).isEqualTo(RfqStatus.DRAFT);

        // La scadenza di oggi è ammessa: la regola esclude solo il passato.
        Rfq today = draft(TODAY);
        today.send(TODAY, NOW);
        assertThat(today.getStatus()).isEqualTo(RfqStatus.SENT);
    }

    @Test
    void sendSetsSentAtAndFreezesTheDocument() {
        Rfq rfq = draft(TODAY.plusDays(7));

        rfq.send(TODAY, NOW);

        assertThat(rfq.getStatus()).isEqualTo(RfqStatus.SENT);
        assertThat(rfq.getSentAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> rfq.send(TODAY, NOW))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> rfq.changeDueDate(TODAY.plusDays(9)))
                .isInstanceOf(RfqNotEditableException.class);
    }

    @Test
    void closeAndCancelFollowTheStateMachineAndLeaveTheStateUntouchedOnRefusal() {
        Rfq rfq = draft(TODAY.plusDays(7));
        rfq.send(TODAY, NOW);

        rfq.close(NOW.plusSeconds(60));

        assertThat(rfq.getStatus()).isEqualTo(RfqStatus.CLOSED);
        assertThat(rfq.getClosedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(rfq.getSentAt()).isEqualTo(NOW);

        // Chiusa: non torna in bozza, non si invia di nuovo e lo stato resta invariato.
        assertThatThrownBy(() -> rfq.close(NOW))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(rfq.getStatus()).isEqualTo(RfqStatus.CLOSED);

        rfq.cancel(NOW.plusSeconds(120));

        assertThat(rfq.getStatus()).isEqualTo(RfqStatus.CANCELLED);
        assertThat(rfq.getCancelledAt()).isEqualTo(NOW.plusSeconds(120));

        // Terminale: nessun ulteriore cambio di stato.
        assertThatThrownBy(() -> rfq.cancel(NOW))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(rfq.getStatus()).isEqualTo(RfqStatus.CANCELLED);
    }

    @Test
    void draftCanBeCancelledWithoutEverBeingSent() {
        Rfq rfq = draft(null);

        rfq.cancel(NOW);

        assertThat(rfq.getStatus()).isEqualTo(RfqStatus.CANCELLED);
        assertThat(rfq.getSentAt()).isNull();
        assertThat(rfq.getCancelledAt()).isEqualTo(NOW);
        assertThat(rfq.getClosedAt()).isNull();
    }
}
