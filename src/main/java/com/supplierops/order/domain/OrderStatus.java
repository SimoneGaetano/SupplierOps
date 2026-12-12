package com.supplierops.order.domain;

/**
 * Stati di approvazione di un ordine e transizioni ammesse.
 *
 * <p>La macchina a stati vive nell'enum, come per richieste di offerta e offerte: ogni metodo che
 * cambia stato chiede prima il permesso a {@link #canTransitionTo(OrderStatus)}, così un rifiuto
 * lascia il documento esattamente com'era. I valori coincidono con il vincolo
 * {@code ck_purchase_order_status} del database.</p>
 *
 * <p>L'adempimento è un secondo stato, indipendente da questo ({@link FulfillmentStatus}): un ordine
 * approvato non è automaticamente consegnato, e un ordine annullato non deve poter risultare
 * ricevuto.</p>
 */
public enum OrderStatus {

    /** Bozza: l'ordine esiste, lo snapshot è stato copiato e nessuno l'ha ancora sottoposto. */
    DRAFT,

    /** In attesa di approvazione: da qui l'ordine si approva, si rifiuta o si annulla. */
    PENDING_APPROVAL,

    /** Approvato da un procurement manager diverso da chi ha creato l'ordine. */
    APPROVED,

    /** Rifiutato con una motivazione obbligatoria: stato terminale. */
    REJECTED,

    /** Annullato prima o dopo l'approvazione: stato terminale, l'ordine resta leggibile. */
    CANCELLED;

    /**
     * Dice se il passaggio a {@code target} è ammesso dalla macchina a stati.
     *
     * <p>L'annullamento è consentito da ogni stato non terminale. Il fatto che esistano consegne non
     * è uno stato dell'ordine: è un'informazione che vive nelle consegne, quindi il rifiuto è nel
     * service ({@code order_has_deliveries}) e non qui.</p>
     *
     * @param target stato di destinazione
     * @return {@code true} se la transizione è ammessa
     */
    public boolean canTransitionTo(OrderStatus target) {
        return switch (this) {
            case DRAFT -> target == PENDING_APPROVAL || target == CANCELLED;
            case PENDING_APPROVAL -> target == APPROVED || target == REJECTED || target == CANCELLED;
            case APPROVED -> target == CANCELLED;
            case REJECTED, CANCELLED -> false;
        };
    }

    /** Uno stato terminale non ammette uscite. */
    public boolean isTerminal() {
        return switch (this) {
            case REJECTED, CANCELLED -> true;
            case DRAFT, PENDING_APPROVAL, APPROVED -> false;
        };
    }
}
