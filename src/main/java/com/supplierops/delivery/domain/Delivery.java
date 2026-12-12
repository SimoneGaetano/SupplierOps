package com.supplierops.delivery.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.supplierops.common.persistence.AuditableEntity;
import com.supplierops.order.domain.PurchaseOrder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Consegna registrata contro un ordine approvato.
 *
 * <p>Non ha stati propri: esiste dal momento in cui viene registrata, con l'istante e l'utente
 * decisi dal server. Non si annulla: una registrazione sbagliata si documenta con un incidente
 * collegato, perché cancellare una consegna significherebbe cancellare un fatto — la merce è
 * arrivata o non è arrivata, e chi ha scritto il dato deve restare tracciabile.</p>
 *
 * <p>Le quantità vivono nelle righe ({@link DeliveryLine}): ogni riga dice quanto è arrivato di una
 * riga d'ordine. La somma di tutte le consegne di un ordine resta il dato di riferimento per
 * l'adempimento, ed è per questo che la registrazione blocca l'ordine prima di leggere.</p>
 */
@Entity
@Table(name = "delivery")
public class Delivery extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @Column(name = "delivered_at", nullable = false)
    private Instant deliveredAt;

    @Column(name = "received_by", nullable = false)
    private UUID receivedBy;

    @Column(length = 1000)
    private String note;

    /** Costruttore richiesto da JPA. */
    protected Delivery() {
    }

    /**
     * Registra una consegna.
     *
     * @param purchaseOrder ordine consegnato, già bloccato e verificato dal service
     * @param deliveredAt istante della registrazione, letto dall'orologio dell'applicazione
     * @param receivedBy utente autenticato che registra: lo decide il server, non il payload
     * @param note annotazione facoltativa sulla consegna
     */
    public Delivery(PurchaseOrder purchaseOrder, Instant deliveredAt, UUID receivedBy, String note) {
        this.purchaseOrder = Objects.requireNonNull(purchaseOrder, "purchaseOrder");
        this.deliveredAt = Objects.requireNonNull(deliveredAt, "deliveredAt");
        this.receivedBy = Objects.requireNonNull(receivedBy, "receivedBy");
        this.note = note;
    }

    public PurchaseOrder getPurchaseOrder() {
        return purchaseOrder;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public UUID getReceivedBy() {
        return receivedBy;
    }

    public String getNote() {
        return note;
    }
}
