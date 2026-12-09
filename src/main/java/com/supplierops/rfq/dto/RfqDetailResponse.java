package com.supplierops.rfq.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.supplierops.rfq.domain.RfqStatus;

/**
 * Dettaglio di una richiesta di offerta, con righe e destinatari.
 *
 * <p>È la risposta di {@code GET /api/v1/rfqs/{id}} e di tutte le azioni sul documento. Righe e
 * invitati sono ordinati nel database (per nome del prodotto e per nome del fornitore), quindi il
 * JSON è stabile e confrontabile nei test.</p>
 */
public record RfqDetailResponse(UUID id, String number, String title, String description,
                                RfqStatus status, LocalDate dueDate, Instant sentAt,
                                Instant closedAt, Instant cancelledAt, Instant awardedAt,
                                Instant createdAt, Instant updatedAt,
                                List<RfqLineResponse> lines,
                                List<RfqInvitedSupplierResponse> suppliers) {
}
