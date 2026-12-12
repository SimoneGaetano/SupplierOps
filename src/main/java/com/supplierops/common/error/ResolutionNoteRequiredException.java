package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * La chiusura di un incidente è arrivata senza una nota utilizzabile.
 *
 * <p>Una contestazione chiusa senza spiegazione non dice cosa è successo: chi legge l'ordine vede
 * un problema risolto e non sa come. La stringa vuota e quella di soli spazi valgono come assenti,
 * come per la motivazione del rifiuto di un ordine.</p>
 */
public class ResolutionNoteRequiredException extends ApiException {

    public ResolutionNoteRequiredException(String incidentId) {
        super(HttpStatus.BAD_REQUEST, ApiErrorCode.RESOLUTION_NOTE_REQUIRED,
                "La chiusura dell'incidente " + incidentId + " richiede una nota");
    }
}
