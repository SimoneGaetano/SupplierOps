package com.supplierops.offer.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Macchina a stati dell'offerta, verificata senza database.
 *
 * <p>Lo stato terminale è la parte che conta: un'offerta con un esito non torna indietro, perché
 * il confronto e l'aggiudicazione si appoggiano su ciò che è stato dichiarato. Il test fissa anche
 * la regola di ritiro, ammesso sia dalla bozza sia dall'offerta presentata.</p>
 */
class OfferStatusTest {

    @Test
    void draftCanBeSubmittedOrWithdrawn() {
        assertThat(OfferStatus.DRAFT.canTransitionTo(OfferStatus.SUBMITTED)).isTrue();
        assertThat(OfferStatus.DRAFT.canTransitionTo(OfferStatus.WITHDRAWN)).isTrue();
        assertThat(OfferStatus.DRAFT.canTransitionTo(OfferStatus.SELECTED)).isFalse();
        assertThat(OfferStatus.DRAFT.canTransitionTo(OfferStatus.REJECTED)).isFalse();
        assertThat(OfferStatus.DRAFT.canTransitionTo(OfferStatus.DRAFT)).isFalse();
    }

    @Test
    void submittedCanBeSelectedRejectedOrWithdrawn() {
        assertThat(OfferStatus.SUBMITTED.canTransitionTo(OfferStatus.SELECTED)).isTrue();
        assertThat(OfferStatus.SUBMITTED.canTransitionTo(OfferStatus.REJECTED)).isTrue();
        assertThat(OfferStatus.SUBMITTED.canTransitionTo(OfferStatus.WITHDRAWN)).isTrue();
        assertThat(OfferStatus.SUBMITTED.canTransitionTo(OfferStatus.SUBMITTED)).isFalse();
        assertThat(OfferStatus.SUBMITTED.canTransitionTo(OfferStatus.DRAFT)).isFalse();
    }

    @Test
    void terminalStatusesDoNotAllowAnyTransition() {
        for (OfferStatus terminal : new OfferStatus[] {
                OfferStatus.SELECTED, OfferStatus.REJECTED, OfferStatus.WITHDRAWN}) {
            assertThat(terminal.isTerminal()).isTrue();
            for (OfferStatus target : OfferStatus.values()) {
                assertThat(terminal.canTransitionTo(target))
                        .as("%s -> %s", terminal, target)
                        .isFalse();
            }
        }
        assertThat(OfferStatus.DRAFT.isTerminal()).isFalse();
        assertThat(OfferStatus.SUBMITTED.isTerminal()).isFalse();
    }
}
