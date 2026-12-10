package com.supplierops.order.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Macchina a stati dell'adempimento.
 *
 * <p>In questa milestone lo stato resta sempre {@code NOT_STARTED}: il test fissa però le transizioni
 * che la registrazione delle consegne potrà usare, così il secondo stato dell'ordine non diventa un
 * semplice campo senza regole. {@code RECEIVED} è terminale: una quantità ricevuta non si annulla.</p>
 */
class FulfillmentStatusTest {

    @Test
    void notStartedCanBecomePartiallyOrFullyReceived() {
        assertThat(FulfillmentStatus.NOT_STARTED.canTransitionTo(FulfillmentStatus.PARTIALLY_RECEIVED))
                .isTrue();
        assertThat(FulfillmentStatus.NOT_STARTED.canTransitionTo(FulfillmentStatus.RECEIVED)).isTrue();
    }

    @Test
    void partialCanOnlyBeCompleted() {
        assertThat(FulfillmentStatus.PARTIALLY_RECEIVED.canTransitionTo(FulfillmentStatus.RECEIVED))
                .isTrue();
        assertThat(FulfillmentStatus.PARTIALLY_RECEIVED.canTransitionTo(FulfillmentStatus.NOT_STARTED))
                .isFalse();
    }

    @Test
    void receivedIsTerminal() {
        for (FulfillmentStatus target : FulfillmentStatus.values()) {
            assertThat(FulfillmentStatus.RECEIVED.canTransitionTo(target))
                    .as("RECEIVED -> %s", target)
                    .isFalse();
        }
    }
}
