package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il fornitore scelto è disattivato e non può essere destinatario di una nuova richiesta di offerta.
 *
 * <p>La disattivazione non cancella l'anagrafica: il fornitore resta leggibile e referenziabile
 * nello storico, ma non entra in nuovi documenti.</p>
 */
public class InactiveSupplierException extends ApiException {

    public InactiveSupplierException(String supplierName) {
        super(HttpStatus.CONFLICT, ApiErrorCode.INACTIVE_SUPPLIER,
                "Il fornitore " + supplierName + " è disattivato e non può essere invitato");
    }

    /**
     * Variante per le azioni successive all'invito, dove il fornitore non viene invitato ma non può
     * comunque presentare offerte né essere selezionato.
     *
     * @param supplierName nome del fornitore disattivato
     * @param operation conseguenza dell'azione rifiutata, già formulata (es. "non può presentare
     *     nuove offerte")
     */
    public InactiveSupplierException(String supplierName, String operation) {
        super(HttpStatus.CONFLICT, ApiErrorCode.INACTIVE_SUPPLIER,
                "Il fornitore " + supplierName + " è disattivato e " + operation);
    }
}
