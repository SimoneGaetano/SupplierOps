package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * La richiesta di offerta non accetta più risposte.
 *
 * <p>Accade in due casi distinti: la richiesta non è stata inviata (o è chiusa, annullata,
 * aggiudicata), oppure è passata la sua data di scadenza. Nessuno dei due è uno stato: la scadenza
 * si valuta in lettura, senza processi pianificati.</p>
 */
public class RfqNotAcceptingOffersException extends ApiException {

    public RfqNotAcceptingOffersException(String rfqNumber, String reason) {
        super(HttpStatus.CONFLICT, ApiErrorCode.RFQ_NOT_ACCEPTING_OFFERS,
                "La richiesta di offerta " + rfqNumber + " non accetta offerte: " + reason);
    }
}
