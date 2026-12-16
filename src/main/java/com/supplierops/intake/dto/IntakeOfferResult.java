package com.supplierops.intake.dto;

/**
 * Risultato di una chiamata di intake, con l'esito che distingue una creazione da una ripetizione.
 *
 * <p>Il corpo è identico nei due casi; a cambiare è lo status HTTP: {@code 201} quando l'offerta
 * nasce, {@code 200} quando la stessa chiave ripropone lo stesso contenuto e l'offerta esiste già.
 * Il chiamante sa così che il suo retry è andato a buon fine senza duplicare nulla.</p>
 *
 * @param response corpo restituito
 * @param replayed {@code true} se l'offerta esisteva già e non è stata riscritta
 */
public record IntakeOfferResult(IntakeOfferResponse response, boolean replayed) {

    /** Offerta appena creata. */
    public static IntakeOfferResult created(IntakeOfferResponse response) {
        return new IntakeOfferResult(response, false);
    }

    /** Offerta già esistente: la chiamata è una ripetizione della stessa richiesta. */
    public static IntakeOfferResult replayed(IntakeOfferResponse response) {
        return new IntakeOfferResult(response, true);
    }
}
