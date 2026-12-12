package com.supplierops.incident.dto;

import java.time.Instant;
import java.util.UUID;

import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.domain.IncidentType;

/**
 * Contestazione in forma leggera, per gli elenchi.
 *
 * <p>Riporta il numero dell'ordine perché è il riferimento con cui si parla del documento; le note e
 * i riferimenti a consegna e riga stanno nel dettaglio, che è una chiamata a parte. {@code resolvedAt}
 * è valorizzato solo dopo la chiusura: serve a distinguere a colpo d'occhio un problema ancora
 * aperto.</p>
 */
public record IncidentSummaryResponse(UUID id, UUID orderId, String orderNumber, IncidentType type,
                                      IncidentStatus status, String description, Instant openedAt,
                                      Instant resolvedAt) {
}
