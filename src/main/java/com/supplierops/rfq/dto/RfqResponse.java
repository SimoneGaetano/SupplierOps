package com.supplierops.rfq.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.supplierops.rfq.domain.RfqStatus;

/**
 * Rappresentazione leggera di una richiesta di offerta nell'elenco.
 *
 * <p>Non contiene righe né destinatari: una pagina di venti documenti con le collezioni annidate
 * richiederebbe decine di query aggiuntive. Il dettaglio, che riguarda un solo documento, le
 * include.</p>
 */
public record RfqResponse(UUID id, String number, String title, RfqStatus status, LocalDate dueDate,
                          Instant sentAt, Instant closedAt, Instant cancelledAt,
                          Instant createdAt, Instant updatedAt) {
}
