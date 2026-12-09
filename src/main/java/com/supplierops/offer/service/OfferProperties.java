package com.supplierops.offer.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametri delle offerte esterni alla logica.
 *
 * <p>La valuta ammessa è una sola e si configura, come previsto dalle regole di dominio sul denaro:
 * in v1 è {@code EUR} e non esiste conversione, quindi un'offerta in un'altra valuta viene
 * rifiutata invece di essere convertita. Il valore vive in {@code application.yml} sotto
 * {@code supplierops.offer.currency}.</p>
 *
 * @param currency codice ISO 4217 accettato per le offerte
 */
@ConfigurationProperties(prefix = "supplierops.offer")
public record OfferProperties(String currency) {

    /** Valuta applicata quando la proprietà non è configurata: in v1 è l'unica ammessa. */
    private static final String DEFAULT_CURRENCY = "EUR";

    /**
     * Normalizza la configurazione: una valuta assente o vuota ricade sul default invece di
     * produrre un errore a runtime al primo documento creato.
     */
    public OfferProperties {
        if (currency == null || currency.isBlank()) {
            currency = DEFAULT_CURRENCY;
        }
    }
}
