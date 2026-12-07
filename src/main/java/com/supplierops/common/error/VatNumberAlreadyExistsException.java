package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Partita IVA già presente in anagrafica.
 *
 * <p>Il service confronta il valore <strong>normalizzato</strong> (spazi rimossi, maiuscolo):
 * "IT12345678901" e "it 123 456 78901" sono lo stesso fornitore e producono lo stesso conflitto.</p>
 */
public class VatNumberAlreadyExistsException extends ApiException {

    public VatNumberAlreadyExistsException(String vatNumber) {
        super(HttpStatus.CONFLICT, ApiErrorCode.SUPPLIER_VAT_ALREADY_EXISTS,
                "Esiste già un fornitore con partita IVA " + vatNumber);
    }
}
