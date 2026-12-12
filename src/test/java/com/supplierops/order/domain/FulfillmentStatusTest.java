package com.supplierops.order.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Macchina a stati dell'adempimento e derivazione dalle quantità.
 *
 * <p>Il primo gruppo di test fissa le transizioni ammesse; il secondo la regola che rende lo stato
 * un dato e non un'opinione: {@code RECEIVED} esiste solo se <strong>tutte</strong> le righe hanno
 * raggiunto la quantità ordinata, e una riga parziale basta a tenere l'ordine in
 * {@code PARTIALLY_RECEIVED}. {@code RECEIVED} è terminale: una quantità ricevuta non si annulla.</p>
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

    @Test
    void nothingDeliveredMeansNotStarted() {
        assertThat(FulfillmentStatus.derive(List.of(new BigDecimal("10"), new BigDecimal("4")),
                List.of(new BigDecimal("0"), new BigDecimal("0"))))
                .isEqualTo(FulfillmentStatus.NOT_STARTED);
    }

    @Test
    void anyReceivedQuantityMakesTheOrderPartiallyReceived() {
        assertThat(FulfillmentStatus.derive(List.of(new BigDecimal("10"), new BigDecimal("4")),
                List.of(new BigDecimal("10"), new BigDecimal("0"))))
                .as("una riga completa non basta")
                .isEqualTo(FulfillmentStatus.PARTIALLY_RECEIVED);
    }

    @Test
    void allLinesCompleteMeansReceived() {
        assertThat(FulfillmentStatus.derive(List.of(new BigDecimal("10"), new BigDecimal("4")),
                List.of(new BigDecimal("10"), new BigDecimal("4"))))
                .isEqualTo(FulfillmentStatus.RECEIVED);
    }

    @Test
    void aSingleLineOrderFollowsTheSameRule() {
        assertThat(FulfillmentStatus.derive(List.of(new BigDecimal("10")),
                List.of(new BigDecimal("9.9999"))))
                .isEqualTo(FulfillmentStatus.PARTIALLY_RECEIVED);
        assertThat(FulfillmentStatus.derive(List.of(new BigDecimal("10")),
                List.of(new BigDecimal("10"))))
                .isEqualTo(FulfillmentStatus.RECEIVED);
    }
}
