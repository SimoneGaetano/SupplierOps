package com.supplierops.offer.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import com.supplierops.common.money.MoneyAmounts;
import com.supplierops.offer.domain.Offer;
import com.supplierops.offer.domain.OfferLine;
import com.supplierops.offer.dto.OfferDetailResponse;
import com.supplierops.offer.dto.OfferLineResponse;
import com.supplierops.offer.dto.OfferSummaryResponse;
import com.supplierops.rfq.domain.RfqLine;

/**
 * Conversione entity → DTO del modulo offerte.
 *
 * <p>Sta nel service, non nel controller: il controller resta sottile e non conosce la forma delle
 * entity. Il totale non è un campo dell'entity e non arriva dal client: lo calcola il chiamante con
 * {@link MoneyAmounts} e lo passa qui, così dettaglio, lista e confronto usano tutti la stessa
 * funzione.</p>
 *
 * <p>La quantità di ogni riga si legge dalla riga della richiesta di offerta
 * ({@link RfqLine#getQuantityRequested()}), non dall'offerta: il documento del fornitore dichiara
 * prezzo e tempi, la base quantitativa è della richiesta.</p>
 */
@Component
public class OfferMapper {

    public OfferSummaryResponse toSummary(Offer offer, BigDecimal total, LocalDate today) {
        return new OfferSummaryResponse(offer.getId(), offer.getRfq().getId(),
                offer.getSupplier().getId(), offer.getSupplier().getName(), offer.getStatus(),
                total, offer.getCurrency(), offer.getValidUntil(), offer.isExpired(today),
                offer.getSource(), offer.getSubmittedAt(), offer.getSelectedAt(),
                offer.getRejectedAt(), offer.getWithdrawnAt());
    }

    public OfferDetailResponse toDetail(Offer offer, List<OfferLine> lines, BigDecimal total,
                                        LocalDate today) {
        return new OfferDetailResponse(offer.getId(), offer.getRfq().getId(),
                offer.getRfq().getNumber(), offer.getSupplier().getId(), offer.getSupplier().getName(),
                offer.getStatus(), total, offer.getCurrency(), offer.getValidUntil(),
                offer.isExpired(today), offer.getNote(), offer.getSource(),
                offer.getIntakeReference(), offer.getSubmittedAt(),
                offer.getWithdrawnAt(), offer.getSelectedAt(), offer.getRejectedAt(),
                offer.getCreatedAt(), offer.getUpdatedAt(),
                lines.stream().map(this::toLine).toList());
    }

    public OfferLineResponse toLine(OfferLine line) {
        RfqLine rfqLine = line.getRfqLine();
        return new OfferLineResponse(line.getId(), rfqLine.getId(), rfqLine.getProduct().getId(),
                rfqLine.getProduct().getSku(), rfqLine.getProduct().getName(),
                rfqLine.getProduct().getUnitOfMeasure(), rfqLine.getQuantityRequested(),
                line.getUnitPrice(),
                MoneyAmounts.lineTotal(line.getUnitPrice(), rfqLine.getQuantityRequested()),
                line.getLeadTimeDays(), line.getNote());
    }
}
