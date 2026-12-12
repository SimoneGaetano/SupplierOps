package com.supplierops.order.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.supplierops.order.domain.PurchaseOrder;
import com.supplierops.order.domain.PurchaseOrderLine;
import com.supplierops.order.dto.OrderDetailResponse;
import com.supplierops.order.dto.OrderLineResponse;
import com.supplierops.order.dto.OrderSummaryResponse;

/**
 * Conversione entity → DTO del modulo ordini.
 *
 * <p>Sta nel service, non nel controller: il controller resta sottile e non conosce la forma delle
 * entity. I totali non si ricalcolano qui, perché sull'ordine sono memorizzati: il mapper li legge
 * così come sono stati verificati, e le uniche funzioni di calcolo restano quelle usate alla
 * creazione e al controllo di coerenza.</p>
 */
@Component
public class OrderMapper {

    public OrderSummaryResponse toSummary(PurchaseOrder order) {
        return new OrderSummaryResponse(order.getId(), order.getNumber(),
                order.getSupplier().getId(), order.getSupplier().getName(), order.getStatus(),
                order.getFulfillmentStatus(), order.getCurrency(), order.getTotalAmount(),
                order.getCreatedAt());
    }

    public OrderDetailResponse toDetail(PurchaseOrder order, List<PurchaseOrderLine> lines) {
        return new OrderDetailResponse(order.getId(), order.getNumber(), order.getOffer().getId(),
                order.getRfq().getId(), order.getRfq().getNumber(), order.getSupplier().getId(),
                order.getSupplier().getName(), order.getStatus(), order.getFulfillmentStatus(),
                order.getCurrency(), order.getSubtotal(), order.getTotalAmount(),
                order.getApprovedBy(), order.getApprovedAt(), order.getRejectionReason(),
                order.getCancelledAt(), order.getCreatedAt(), order.getUpdatedAt(),
                lines.stream().map(this::toLine).toList());
    }

    public OrderLineResponse toLine(PurchaseOrderLine line) {
        return new OrderLineResponse(line.getId(), line.getOfferLine().getId(),
                line.getProduct().getId(), line.getProduct().getSku(), line.getDescriptionSnapshot(),
                line.getUnitOfMeasureSnapshot(), line.getUnitPriceSnapshot(),
                line.getLeadTimeDaysSnapshot(), line.getQuantityOrdered(), line.getLineTotal(),
                line.getQuantityReceived());
    }
}
