package com.supplierops.offer.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.supplierops.offer.domain.OfferSource;
import com.supplierops.offer.domain.OfferStatus;

/**
 * Dettaglio di un'offerta, con le righe e il totale ricalcolato.
 *
 * <p>Il numero leggibile della richiesta di offerta è incluso perché è il modo in cui buyer e
 * fornitori si parlano; il resto è la stessa informazione della forma leggera più le righe e la
 * nota. Il totale è la somma delle righe arrotondate, non un valore memorizzato: due letture della
 * stessa offerta non possono dare risultati diversi.</p>
 *
 * <p>{@code source} dice se la bozza è stata registrata a mano o creata dall'endpoint di intake;
 * {@code intakeReference} è la chiave di idempotenza che l'ha prodotta e vale {@code null} per le
 * offerte manuali. Sono dati di provenienza, non di stato: un'offerta creata da un documento resta
 * una bozza da presentare.</p>
 */
public record OfferDetailResponse(UUID id, UUID rfqId, String rfqNumber, UUID supplierId,
                                  String supplierName, OfferStatus status, BigDecimal total,
                                  String currency, LocalDate validUntil, boolean expired,
                                  String note, OfferSource source, String intakeReference,
                                  Instant submittedAt, Instant withdrawnAt,
                                  Instant selectedAt, Instant rejectedAt,
                                  Instant createdAt, Instant updatedAt,
                                  List<OfferLineResponse> lines) {
}
