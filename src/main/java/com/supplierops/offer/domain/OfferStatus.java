package com.supplierops.offer.domain;

/**
 * Stati di un'offerta e transizioni ammesse.
 *
 * <p>La macchina a stati vive nell'enum, come per le richieste di offerta: ogni metodo che cambia
 * stato chiede prima il permesso a {@link #canTransitionTo(OfferStatus)}, così nessuna rotta può
 * inventare un passaggio. I valori coincidono con il vincolo {@code ck_offer_status} del database.</p>
 *
 * <p>La scadenza non è uno stato: un'offerta {@code SUBMITTED} resta {@code SUBMITTED} anche dopo
 * la data di validità dichiarata, e a cambiare è solo ciò che si può fare con essa — non si
 * seleziona più. Il tempo non produce quindi transizioni implicite.</p>
 */
public enum OfferStatus {

    /** Bozza: righe, nota e validità sono ancora modificabili, il fornitore non ha dichiarato nulla. */
    DRAFT,

    /** Presentata: l'offerta è una dichiarazione del fornitore e partecipa al confronto. */
    SUBMITTED,

    /** Vincitrice: una sola per richiesta di offerta, protetta da indice unico parziale. */
    SELECTED,

    /** Non scelta: esito definitivo quando la richiesta viene aggiudicata a un'altra offerta. */
    REJECTED,

    /** Ritirata prima dell'aggiudicazione, da bozza o da presentata. */
    WITHDRAWN;

    /**
     * Dice se il passaggio a {@code target} è ammesso dalla macchina a stati.
     *
     * @param target stato di destinazione
     * @return {@code true} se la transizione è ammessa
     */
    public boolean canTransitionTo(OfferStatus target) {
        return switch (this) {
            case DRAFT -> target == SUBMITTED || target == WITHDRAWN;
            case SUBMITTED -> target == SELECTED || target == REJECTED || target == WITHDRAWN;
            case SELECTED, REJECTED, WITHDRAWN -> false;
        };
    }

    /** Uno stato terminale non ammette uscite. */
    public boolean isTerminal() {
        return switch (this) {
            case SELECTED, REJECTED, WITHDRAWN -> true;
            case DRAFT, SUBMITTED -> false;
        };
    }
}
