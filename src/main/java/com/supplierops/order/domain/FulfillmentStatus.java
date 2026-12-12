package com.supplierops.order.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * Stato di adempimento di un ordine: quanto è stato consegnato rispetto a quanto ordinato.
 *
 * <p>È separato dallo stato di approvazione perché sono due processi diversi: un ordine appena
 * approvato non ha ancora ricevuto nulla, e un ordine può essere annullato senza essere mai
 * consegnato. Non è un campo scelto dal client né dall'utente: si ricava dalle quantità con
 * {@link #derive(List, List)}, quindi non può contraddirle.</p>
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

    /**
     * Ricava lo stato di adempimento dalle quantità, invece di leggerlo da un campo scelto da
     * qualcuno.
     *
     * <p>È la regola che tiene insieme il documento: {@code RECEIVED} esiste solo quando
     * <strong>tutte</strong> le righe hanno raggiunto la quantità ordinata, quindi un ordine non può
     * risultare ricevuto con una riga incompleta. Il calcolo si fa sulle quantità appena aggiornate,
     * nella stessa transazione della consegna: fidarsi di un valore letto prima significherebbe
     * decidere lo stato sulla base di ciò che il database conteneva un momento fa.</p>
     *
     * @param quantitiesOrdered quantità ordinate, una per riga
     * @param quantitiesReceived quantità ricevute cumulate, nello stesso ordine
     * @return lo stato che i numeri descrivono
     * @throws IllegalArgumentException se gli elenchi non hanno la stessa lunghezza
     */
    public static FulfillmentStatus derive(List<BigDecimal> quantitiesOrdered,
                                           List<BigDecimal> quantitiesReceived) {
        if (quantitiesOrdered.size() != quantitiesReceived.size()) {
            throw new IllegalArgumentException("Ordinate e ricevute devono avere la stessa lunghezza");
        }
        boolean anyReceived = false;
        boolean allComplete = true;
        for (int index = 0; index < quantitiesOrdered.size(); index++) {
            BigDecimal received = quantitiesReceived.get(index);
            if (received.signum() > 0) {
                anyReceived = true;
            }
            if (received.compareTo(quantitiesOrdered.get(index)) < 0) {
                allComplete = false;
            }
        }
        // Nessuna riga completa: o non è arrivato nulla, o è arrivato meno del dovuto ovunque.
        if (allComplete && !quantitiesOrdered.isEmpty()) {
            return RECEIVED;
        }
        return anyReceived ? PARTIALLY_RECEIVED : NOT_STARTED;
    }
}
