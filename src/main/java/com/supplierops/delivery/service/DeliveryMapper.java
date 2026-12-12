package com.supplierops.delivery.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;

import com.supplierops.delivery.domain.Delivery;
import com.supplierops.delivery.domain.DeliveryLine;
import com.supplierops.delivery.dto.DeliveryDetailResponse;
import com.supplierops.delivery.dto.DeliveryLineResponse;
import com.supplierops.delivery.dto.DeliverySummaryResponse;

/**
 * Conversione entity → DTO del modulo consegne.
 *
 * <p>Sta nel service, non nel controller: il controller resta sottile e non conosce la forma delle
 * entity. Descrizione e unità di misura si leggono dallo snapshot della riga d'ordine, non dal
 * catalogo, così la consegna racconta ciò che era stato ordinato.</p>
 */
@Component
public class DeliveryMapper {

    public DeliverySummaryResponse toSummary(Delivery delivery, int lineCount,
                                             BigDecimal totalQuantity) {
        return new DeliverySummaryResponse(delivery.getId(), delivery.getDeliveredAt(),
                delivery.getReceivedBy(), lineCount, totalQuantity, delivery.getNote());
    }

    public DeliveryDetailResponse toDetail(Delivery delivery, List<DeliveryLine> lines) {
        return new DeliveryDetailResponse(delivery.getId(),
                delivery.getPurchaseOrder().getId(), delivery.getPurchaseOrder().getNumber(),
                delivery.getDeliveredAt(), delivery.getReceivedBy(), delivery.getNote(),
                delivery.getCreatedAt(), lines.stream().map(this::toLine).toList());
    }

    public DeliveryLineResponse toLine(DeliveryLine line) {
        return new DeliveryLineResponse(line.getId(), line.getPurchaseOrderLine().getId(),
                line.getPurchaseOrderLine().getProduct().getId(),
                line.getPurchaseOrderLine().getProduct().getSku(),
                line.getPurchaseOrderLine().getDescriptionSnapshot(),
                line.getPurchaseOrderLine().getUnitOfMeasureSnapshot(),
                line.getQuantityDelivered(), line.getNote());
    }
}
