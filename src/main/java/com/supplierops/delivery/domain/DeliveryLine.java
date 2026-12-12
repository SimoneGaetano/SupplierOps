package com.supplierops.delivery.domain;

import java.math.BigDecimal;
import java.util.Objects;

import com.supplierops.common.persistence.AuditableEntity;
import com.supplierops.order.domain.PurchaseOrderLine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Riga di consegna: quanto è arrivato di una riga d'ordine.
 *
 * <p>Punta alla riga d'ordine e non la sostituisce: la quantità ordinata, lo snapshot di
 * descrizione e il prezzo restano dove sono. La riga di consegna è un fatto puntuale ("in questa
 * consegna sono arrivati 4 pezzi"), mentre {@code quantity_received} sulla riga d'ordine è la somma
 * di tutti i fatti. La stessa riga d'ordine non può comparire due volte nella stessa consegna: due
 * righe da sommare sarebbero una registrazione ambigua, e il database lo impedisce con un vincolo
 * unico.</p>
 */
@Entity
@Table(name = "delivery_line")
public class DeliveryLine extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_id", nullable = false)
    private Delivery delivery;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_line_id", nullable = false)
    private PurchaseOrderLine purchaseOrderLine;

    @Column(name = "quantity_delivered", nullable = false, precision = 18, scale = 4)
    private BigDecimal quantityDelivered;

    @Column(length = 500)
    private String note;

    /** Costruttore richiesto da JPA. */
    protected DeliveryLine() {
    }

    /**
     * @param delivery consegna di appartenenza
     * @param purchaseOrderLine riga d'ordine consegnata, verificata dal service
     * @param quantityDelivered quantità di questa consegna, maggiore di zero
     * @param note annotazione facoltativa sulla riga
     */
    public DeliveryLine(Delivery delivery, PurchaseOrderLine purchaseOrderLine,
                        BigDecimal quantityDelivered, String note) {
        this.delivery = Objects.requireNonNull(delivery, "delivery");
        this.purchaseOrderLine = Objects.requireNonNull(purchaseOrderLine, "purchaseOrderLine");
        this.quantityDelivered = Objects.requireNonNull(quantityDelivered, "quantityDelivered");
        this.note = note;
    }

    public Delivery getDelivery() {
        return delivery;
    }

    public PurchaseOrderLine getPurchaseOrderLine() {
        return purchaseOrderLine;
    }

    public BigDecimal getQuantityDelivered() {
        return quantityDelivered;
    }

    public String getNote() {
        return note;
    }
}
