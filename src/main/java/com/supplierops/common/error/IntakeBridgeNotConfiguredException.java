package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il ponte verso il webhook n8n non è configurato su questo server: {@code 503}.
 *
 * <p>Come per la chiave dell'endpoint di intake, un URL mancante non deve diventare un ponte
 * aperto né un errore interno: il servizio risponde che il ponte è spento e l'interfaccia mostra
 * la sezione oscurata. Nei test e sulla demo pubblica il valore è vuoto.</p>
 */
public class IntakeBridgeNotConfiguredException extends ApiException {

    public IntakeBridgeNotConfiguredException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.INTAKE_BRIDGE_NOT_CONFIGURED,
                "Ponte di intake non configurato: il webhook n8n non è impostato su questo server");
    }
}
