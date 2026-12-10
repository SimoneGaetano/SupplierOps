package com.supplierops.order.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Macchina a stati dell'approvazione di un ordine.
 *
 * <p>Il test fissa le transizioni ammesse una per una: l'annullamento è l'unico passaggio che esce da
 * uno stato "buono", e da rifiutato o annullato non si esce più. È il contratto che i service
 * ereditano senza doverlo ripetere.</p>
 */
class OrderStatusTest {

    @Test
    void draftCanBeSubmittedOrCancelled() {
        assertThat(OrderStatus.DRAFT.canTransitionTo(OrderStatus.PENDING_APPROVAL)).isTrue();
        assertThat(OrderStatus.DRAFT.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.DRAFT.canTransitionTo(OrderStatus.APPROVED)).isFalse();
        assertThat(OrderStatus.DRAFT.canTransitionTo(OrderStatus.REJECTED)).isFalse();
    }

    @Test
    void pendingCanBeApprovedRejectedOrCancelled() {
        assertThat(OrderStatus.PENDING_APPROVAL.canTransitionTo(OrderStatus.APPROVED)).isTrue();
        assertThat(OrderStatus.PENDING_APPROVAL.canTransitionTo(OrderStatus.REJECTED)).isTrue();
        assertThat(OrderStatus.PENDING_APPROVAL.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.PENDING_APPROVAL.canTransitionTo(OrderStatus.DRAFT)).isFalse();
    }

    @Test
    void approvedCanOnlyBeCancelled() {
        assertThat(OrderStatus.APPROVED.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.APPROVED.canTransitionTo(OrderStatus.PENDING_APPROVAL)).isFalse();
        assertThat(OrderStatus.APPROVED.canTransitionTo(OrderStatus.REJECTED)).isFalse();
    }

    @Test
    void rejectedAndCancelledAreTerminal() {
        for (OrderStatus terminal : new OrderStatus[] {OrderStatus.REJECTED, OrderStatus.CANCELLED}) {
            for (OrderStatus target : OrderStatus.values()) {
                assertThat(terminal.canTransitionTo(target))
                        .as("%s -> %s", terminal, target)
                        .isFalse();
            }
            assertThat(terminal.isTerminal()).isTrue();
        }
        assertThat(OrderStatus.DRAFT.isTerminal()).isFalse();
        assertThat(OrderStatus.PENDING_APPROVAL.isTerminal()).isFalse();
        assertThat(OrderStatus.APPROVED.isTerminal()).isFalse();
    }
}
