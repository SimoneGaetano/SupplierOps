package com.supplierops.rfq.domain;

/**
 * Stati di una richiesta di offerta e transizioni ammesse.
 *
 * <p>La macchina a stati vive qui, non nel controller: un metodo del service che cambia stato
 * chiede prima il permesso a {@link #canTransitionTo(RfqStatus)}, così nessuna rotta può inventare
 * un passaggio. I valori coincidono con il vincolo {@code ck_rfq_status} del database.</p>
 *
 * <p>{@code AWARDED} esiste nel modello perché lo produce la selezione dell'offerta: in questa
 * milestone nessun endpoint lo raggiunge, quindi una richiesta di offerta si ferma a {@code SENT},
 * {@code CLOSED} o {@code CANCELLED}.</p>
 */
public enum RfqStatus {

    /** Bozza: righe, destinatari e scadenza sono ancora modificabili. */
    DRAFT,

    /** Inviata ai fornitori invitati: il documento è congelato. */
    SENT,

    /** Chiusa esplicitamente: non si accettano più risposte. Ammette ancora l'aggiudicazione. */
    CLOSED,

    /** Annullata: stato terminale, raggiungibile da bozza, inviata e chiusa. */
    CANCELLED,

    /** Aggiudicata a un'offerta selezionata: stato terminale, prodotto solo dalla selezione. */
    AWARDED;

    /**
     * Dice se il passaggio a {@code target} è ammesso dalla macchina a stati.
     *
     * <p>La scadenza non compare: superare la data non cambia lo stato, rende solo la richiesta non
     * più appetibile per nuove offerte. Il tempo non produce quindi transizioni implicite.</p>
     */
    public boolean canTransitionTo(RfqStatus target) {
        return switch (this) {
            case DRAFT -> target == SENT || target == CANCELLED;
            case SENT -> target == CLOSED || target == CANCELLED || target == AWARDED;
            case CLOSED -> target == CANCELLED || target == AWARDED;
            case CANCELLED, AWARDED -> false;
        };
    }

    /** Uno stato terminale non ammette uscite. */
    public boolean isTerminal() {
        return switch (this) {
            case CANCELLED, AWARDED -> true;
            case DRAFT, SENT, CLOSED -> false;
        };
    }
}
