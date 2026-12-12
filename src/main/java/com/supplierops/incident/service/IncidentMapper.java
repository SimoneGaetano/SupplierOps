package com.supplierops.incident.service;

import org.springframework.stereotype.Component;

import com.supplierops.incident.domain.Incident;
import com.supplierops.incident.dto.IncidentDetailResponse;
import com.supplierops.incident.dto.IncidentSummaryResponse;

/**
 * Conversione entity → DTO del modulo incidenti.
 *
 * <p>I riferimenti a consegna e riga di consegna diventano identificativi, non entity: il client
 * conosce già quelle rotte e non deve ricevere un documento annidato. L'ordine compare con numero e
 * identificativo, perché è il contesto in cui la contestazione ha senso.</p>
 */
@Component
public class IncidentMapper {

    public IncidentSummaryResponse toSummary(Incident incident) {
        return new IncidentSummaryResponse(incident.getId(), incident.getPurchaseOrder().getId(),
                incident.getPurchaseOrder().getNumber(), incident.getType(), incident.getStatus(),
                incident.getDescription(), incident.getOpenedAt(), incident.getResolvedAt());
    }

    public IncidentDetailResponse toDetail(Incident incident) {
        return new IncidentDetailResponse(incident.getId(), incident.getPurchaseOrder().getId(),
                incident.getPurchaseOrder().getNumber(),
                incident.getDelivery() == null ? null : incident.getDelivery().getId(),
                incident.getDeliveryLine() == null ? null : incident.getDeliveryLine().getId(),
                incident.getType(), incident.getStatus(), incident.getDescription(),
                incident.getOpenedBy(), incident.getOpenedAt(), incident.getResolvedBy(),
                incident.getResolvedAt(), incident.getResolutionNote(), incident.getCreatedAt(),
                incident.getUpdatedAt());
    }
}
