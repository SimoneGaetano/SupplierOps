package com.supplierops.rfq.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.domain.RfqInvitedSupplier;
import com.supplierops.rfq.domain.RfqLine;
import com.supplierops.rfq.dto.RfqDetailResponse;
import com.supplierops.rfq.dto.RfqInvitedSupplierResponse;
import com.supplierops.rfq.dto.RfqLineResponse;
import com.supplierops.rfq.dto.RfqResponse;

/**
 * Conversione entity → DTO del modulo richieste di offerta.
 *
 * <p>Sta nel service, non nel controller: il controller resta sottile e non conosce la forma delle
 * entity. La lista e il dettaglio sono due tipi diversi perché solo il dettaglio include righe e
 * destinatari, che nella lista non vengono caricati.</p>
 */
@Component
public class RfqMapper {

    public RfqResponse toResponse(Rfq rfq) {
        return new RfqResponse(rfq.getId(), rfq.getNumber(), rfq.getTitle(), rfq.getStatus(),
                rfq.getDueDate(), rfq.getSentAt(), rfq.getClosedAt(), rfq.getCancelledAt(),
                rfq.getCreatedAt(), rfq.getUpdatedAt());
    }

    public RfqDetailResponse toDetail(Rfq rfq, List<RfqLine> lines,
                                      List<RfqInvitedSupplier> invitedSuppliers) {
        List<RfqLineResponse> lineResponses = lines.stream().map(this::toLine).toList();
        List<RfqInvitedSupplierResponse> supplierResponses = invitedSuppliers.stream()
                .map(this::toInvitedSupplier)
                .toList();
        return new RfqDetailResponse(rfq.getId(), rfq.getNumber(), rfq.getTitle(),
                rfq.getDescription(), rfq.getStatus(), rfq.getDueDate(), rfq.getSentAt(),
                rfq.getClosedAt(), rfq.getCancelledAt(), rfq.getAwardedAt(), rfq.getCreatedAt(),
                rfq.getUpdatedAt(), lineResponses, supplierResponses);
    }

    private RfqLineResponse toLine(RfqLine line) {
        return new RfqLineResponse(line.getId(), line.getProduct().getId(),
                line.getProduct().getSku(), line.getProduct().getName(),
                line.getProduct().getUnitOfMeasure(), line.getQuantityRequested(), line.getNote());
    }

    private RfqInvitedSupplierResponse toInvitedSupplier(RfqInvitedSupplier invitedSupplier) {
        return new RfqInvitedSupplierResponse(invitedSupplier.getSupplier().getId(),
                invitedSupplier.getSupplier().getName(), invitedSupplier.getSupplier().isActive(),
                invitedSupplier.getInvitedAt());
    }
}
