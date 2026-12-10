package com.supplierops.offer.domain;

import java.math.BigDecimal;
import java.util.Objects;

import com.supplierops.common.persistence.AuditableEntity;
import com.supplierops.rfq.domain.RfqLine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Riga di un'offerta: quanto costa e in quanto tempo un prodotto richiesto.
 *
 * <p>La riga punta alla riga della richiesta di offerta e <strong>non</strong> ripete la quantità:
 * la base quantitativa è una sola per tutte le offerte della stessa richiesta, altrimenti due
 * offerte non sarebbero confrontabili. Porta solo prezzo unitario, giorni di consegna e una nota
 * facoltativa.</p>
 *
 * <p>Il totale è una funzione di prezzo e quantità ({@link com.supplierops.common.money.MoneyAmounts})
 * e non viene salvato. Lo snapshot dei valori commerciali nascerà con l'ordine, dove serve davvero:
 * finché l'offerta è una proposta, il dato che conta è il prezzo dichiarato.</p>
 */
@Entity
@Table(name = "offer_line")
public class OfferLine extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id", nullable = false)
    private Offer offer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rfq_line_id", nullable = false)
    private RfqLine rfqLine;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "lead_time_days", nullable = false)
    private Integer leadTimeDays;

    @Column(length = 500)
    private String note;

    /** Costruttore richiesto da JPA. */
    protected OfferLine() {
    }

    /**
     * @param offer offerta di appartenenza
     * @param rfqLine riga della richiesta di offerta quotata, già verificata dal service
     * @param unitPrice prezzo unitario, maggiore di zero
     * @param leadTimeDays giorni di consegna dichiarati, maggiori o uguali a zero
     */
    public OfferLine(Offer offer, RfqLine rfqLine, BigDecimal unitPrice, Integer leadTimeDays) {
        this.offer = Objects.requireNonNull(offer, "offer");
        this.rfqLine = Objects.requireNonNull(rfqLine, "rfqLine");
        this.unitPrice = Objects.requireNonNull(unitPrice, "unitPrice");
        this.leadTimeDays = Objects.requireNonNull(leadTimeDays, "leadTimeDays");
    }

    public Offer getOffer() {
        return offer;
    }

    public RfqLine getRfqLine() {
        return rfqLine;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public Integer getLeadTimeDays() {
        return leadTimeDays;
    }

    public String getNote() {
        return note;
    }

    /** Nota facoltativa sulla riga: {@code null} significa che non c'è. */
    public void changeNote(String note) {
        this.note = note;
    }
}
