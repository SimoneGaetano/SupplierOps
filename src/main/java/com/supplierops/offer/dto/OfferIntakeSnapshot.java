package com.supplierops.offer.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.supplierops.offer.domain.OfferSource;
import com.supplierops.offer.domain.OfferStatus;

/**
 * Offerta creata dall'intake, in forma di sola lettura e senza riferimenti interni.
 *
 * <p>Serve all'idempotenza dell'endpoint di intake: quando arriva una chiave già conosciuta,
 * l'endpoint confronta il corpo della richiesta con l'offerta che quella chiave ha già prodotto.
 * Il confronto avviene su ciò che il documento dichiara (numero della richiesta, partita IVA,
 * valuta, validità, nota e righe per SKU), non su identificativi interni: è lo stesso insieme di
 * dati che l'intake ha inviato.</p>
 *
 * <p>Vive nel modulo offerte perché solo questo modulo conosce la forma dell'offerta e delle sue
 * righe; l'intake lo ottiene da un caso d'uso pubblico del service.</p>
 *
 * <p>La validità e i giorni di consegna sono {@code null} solo per documenti malformati; le colonne
 * del database sono obbligatorie, quindi un'offerta persistita li ha sempre.</p>
 */
public record OfferIntakeSnapshot(UUID offerId, OfferStatus status, OfferSource source,
                                  String rfqNumber, String supplierVatNumber, String currency,
                                  LocalDate validUntil, String note, List<Line> lines) {

    /**
     * Riga come l'ha dichiarata il documento: SKU del prodotto, prezzo unitario, tempi e nota.
     *
     * @param sku SKU del prodotto della riga della richiesta
     * @param unitPrice prezzo unitario
     * @param leadTimeDays giorni di consegna
     * @param note nota facoltativa della riga, {@code null} se assente
     */
    public record Line(String sku, BigDecimal unitPrice, Integer leadTimeDays, String note) {
    }
}
