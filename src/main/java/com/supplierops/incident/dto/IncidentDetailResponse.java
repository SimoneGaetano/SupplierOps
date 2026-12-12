package com.supplierops.incident.dto;

import java.time.Instant;
import java.util.UUID;

import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.domain.IncidentType;

/**
 * Dettaglio di una contestazione, con i riferimenti e l'esito.
 *
 * <p>{@code deliveryId} e {@code deliveryLineId} sono presenti solo quando la contestazione li
 * riguarda. {@code openedBy}, {@code openedAt}, {@code resolvedBy}, {@code resolvedAt} e
 * {@code resolutionNote} sono i campi che rendono ricostruibile la storia: chi ha aperto il
 * problema e chi lo ha chiuso, quando e con quale spiegazione.</p>
 */
public record IncidentDetailResponse(UUID id, UUID orderId, String orderNumber, UUID deliveryId,
                                     UUID deliveryLineId, IncidentType type, IncidentStatus status,
                                     String description, UUID openedBy, Instant openedAt,
                                     UUID resolvedBy, Instant resolvedAt, String resolutionNote,
                                     Instant createdAt, Instant updatedAt) {
}
