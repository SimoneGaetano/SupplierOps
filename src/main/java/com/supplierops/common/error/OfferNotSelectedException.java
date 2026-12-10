package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il documento indicato non è un'offerta selezionata, quindi non può produrre un ordine.
 *
 * <p>È un conflitto e non un errore di validazione: l'identificativo esiste e il payload è
 * corretto, ma lo stato del documento non ammette l'operazione.</p>
 */
public class OfferNotSelectedException extends ApiException {

    public OfferNotSelectedException(String documentReference, String status) {
        super(HttpStatus.CONFLICT, ApiErrorCode.OFFER_NOT_SELECTED,
                "L'offerta della richiesta " + documentReference
                        + " non è selezionata (stato " + status + ")");
    }
}
