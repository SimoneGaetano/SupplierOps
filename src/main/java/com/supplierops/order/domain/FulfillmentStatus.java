package com.supplierops.order.domain;

/**
 * Stato di adempimento di un ordine: quanto è stato consegnato rispetto a quanto ordinato.
 *
 * <p>È separato dallo stato di approvazione perché sono due processi diversi: un ordine appena
 * approvato non ha ancora ricevuto nulla, e un ordine può essere annullato senza essere mai
 * consegnato. In questa milestone lo stato nasce {@code NOT_STARTED} e resta tale: le consegne
 * arrivano nella milestone successiva.</p>
 */
public enum FulfillmentStatus {

    /** Nessuna consegna registrata. */
    NOT_STARTED,

    /** Almeno una consegna registrata, con quantità cumulate inferiori a quelle ordinate. */
    PARTIALLY_RECEIVED,

    /** Tutte le righe complete: si raggiunge solo con la quantità ordinata su ogni riga. */
    RECEIVED;

    /**
     * Dice se il passaggio a {@code target} è ammesso dalla macchina a stati.
     *
     * @param target stato di destinazione
     * @return {@code true} se la transizione è ammessa
     */
    public boolean canTransitionTo(FulfillmentStatus target) {
        return switch (this) {
            case NOT_STARTED -> target == PARTIALLY_RECEIVED || target == RECEIVED;
            case PARTIALLY_RECEIVED -> target == RECEIVED;
            case RECEIVED -> false;
        };
    }
}
