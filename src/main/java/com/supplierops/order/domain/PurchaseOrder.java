package com.supplierops.order.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.supplierops.common.error.InvalidStateTransitionException;
import com.supplierops.common.error.OrderNotDeliverableException;
import com.supplierops.common.error.SelfApprovalForbiddenException;
import com.supplierops.common.persistence.AuditableEntity;
import com.supplierops.offer.domain.Offer;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.supplier.domain.Supplier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Ordine d'acquisto derivato da un'offerta selezionata.
 *
 * <p>L'ordine nasce <strong>manualmente</strong> e in bozza: chi compra rilegge lo snapshot prima di
 * sottoporlo ad approvazione. Il documento conserva due stati indipendenti — approvazione e
 * adempimento — perché un ordine approvato non è ancora consegnato.</p>
 *
 * <p>I totali sono <strong>memorizzati</strong>, a differenza di quelli dell'offerta che si
 * ricalcolano a ogni lettura: un ordine è un impegno verso il fornitore e deve dire sempre lo stesso
 * importo. Per questo vengono riverificati sulle righe prima dell'invio in approvazione e prima
 * dell'approvazione stessa.</p>
 *
 * <p>L'approvazione non può essere fatta da chi ha creato l'ordine, anche se è un procurement
 * manager: la regola è verificata qui perché richiede {@code created_by}, che il payload non
 * fornisce e il token dell'approvatore non contiene.</p>
 */
@Entity
@Table(name = "purchase_order")
public class PurchaseOrder extends AuditableEntity {

    @Column(nullable = false, length = 24)
    private String number;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id", nullable = false)
    private Offer offer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rfq_id", nullable = false)
    private Rfq rfq;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment_status", nullable = false, length = 24)
    private FulfillmentStatus fulfillmentStatus;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    /**
     * Versione per il locking ottimistico.
     *
     * <p>Serve all'approvazione: due approvazioni simultanee dello stesso ordine devono produrre un
     * solo esito. La seconda trova la riga già modificata e fallisce con un conflitto invece di
     * sovrascrivere l'approvatore.</p>
     */
    @Version
    @Column(nullable = false)
    private long version;

    /** Costruttore richiesto da JPA. */
    protected PurchaseOrder() {
    }

    /**
     * Crea una bozza: stato e adempimento iniziali non sono parametri perché nessun client può
     * sceglierli.
     *
     * @param number numero leggibile già composto dal service
     * @param offer offerta selezionata di provenienza, già verificata dal service
     * @param rfq richiesta di offerta dell'offerta, denormalizzata per le ricerche
     * @param supplier fornitore dell'offerta, denormalizzato per le ricerche
     * @param currency valuta copiata dall'offerta
     * @param subtotal somma delle righe già arrotondate, calcolata dal service
     */
    public PurchaseOrder(String number, Offer offer, Rfq rfq, Supplier supplier, String currency,
                         BigDecimal subtotal) {
        this.number = Objects.requireNonNull(number, "number");
        this.offer = Objects.requireNonNull(offer, "offer");
        this.rfq = Objects.requireNonNull(rfq, "rfq");
        this.supplier = Objects.requireNonNull(supplier, "supplier");
        this.currency = Objects.requireNonNull(currency, "currency");
        this.subtotal = Objects.requireNonNull(subtotal, "subtotal");
        // In v1 non esistono imposte né spese accessorie: il totale coincide con il subtotale.
        this.totalAmount = subtotal;
        this.status = OrderStatus.DRAFT;
        this.fulfillmentStatus = FulfillmentStatus.NOT_STARTED;
    }

    public String getNumber() {
        return number;
    }

    public Offer getOffer() {
        return offer;
    }

    public Rfq getRfq() {
        return rfq;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public FulfillmentStatus getFulfillmentStatus() {
        return fulfillmentStatus;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    /** Istante dell'annullamento: valorizzato solo dallo stato {@link OrderStatus#CANCELLED}. */
    public Instant getCancelledAt() {
        return cancelledAt;
    }

    /**
     * Sottopone l'ordine ad approvazione.
     *
     * <p>Le precondizioni sul contenuto — righe presenti e totali coerenti — sono del service, che
     * legge le righe: qui resta il solo controllo di stato.</p>
     *
     * @param now istante della transizione
     * @throws InvalidStateTransitionException se l'ordine non è in bozza
     */
    public void submit(Instant now) {
        requireTransitionTo(OrderStatus.PENDING_APPROVAL);
        status = OrderStatus.PENDING_APPROVAL;
    }

    /**
     * Approva l'ordine registrando chi lo ha fatto e quando.
     *
     * @param approverId utente autenticato che approva
     * @param now istante dell'approvazione
     * @throws InvalidStateTransitionException se l'ordine non è in attesa di approvazione
     * @throws SelfApprovalForbiddenException se l'approvatore è chi ha creato l'ordine
     */
    public void approve(UUID approverId, Instant now) {
        requireTransitionTo(OrderStatus.APPROVED);
        if (approverId != null && approverId.equals(getCreatedBy())) {
            throw new SelfApprovalForbiddenException(number);
        }
        status = OrderStatus.APPROVED;
        approvedBy = approverId;
        approvedAt = now;
    }

    /**
     * Rifiuta l'ordine con una motivazione già validata dal service.
     *
     * @param reason motivazione non vuota
     * @param now istante del rifiuto
     * @throws InvalidStateTransitionException se l'ordine non è in attesa di approvazione
     */
    public void reject(String reason, Instant now) {
        requireTransitionTo(OrderStatus.REJECTED);
        this.status = OrderStatus.REJECTED;
        this.rejectionReason = Objects.requireNonNull(reason, "reason");
    }

    /**
     * Annulla l'ordine: da qui non è più modificabile in alcun modo.
     *
     * <p>Un ordine con consegne già registrate non arriva qui: la merce è un fatto e "annullato"
     * significherebbe che l'impegno non esiste più. Il rifiuto vive nel service, che è l'unico a
     * poter interrogare le consegne.</p>
     *
     * @param now istante dell'annullamento
     * @throws InvalidStateTransitionException se l'ordine è già rifiutato o annullato
     */
    public void cancel(Instant now) {
        requireTransitionTo(OrderStatus.CANCELLED);
        status = OrderStatus.CANCELLED;
        cancelledAt = now;
    }

    /**
     * Verifica che l'ordine sia nello stato in cui la merce può arrivare.
     *
     * <p>Si consegna solo su un ordine <strong>approvato</strong>: prima nessuno ha autorizzato
     * l'acquisto, dopo un rifiuto o un annullamento la merce non è più attesa.</p>
     *
     * @throws OrderNotDeliverableException se lo stato non è {@link OrderStatus#APPROVED}
     */
    public void requireDeliverable() {
        if (status != OrderStatus.APPROVED) {
            throw new OrderNotDeliverableException(number, status.name());
        }
    }

    /**
     * Riallinea l'adempimento alle quantità appena aggiornate.
     *
     * <p>Lo stato non si sceglie: si ricava dalle righe con {@link FulfillmentStatus#derive}. Va
     * chiamato dentro la transazione che ha registrato la consegna, dopo aver scritto le quantità,
     * così {@code RECEIVED} non può comparire su un ordine con righe incomplete. Un passaggio non
     * ammesso dalla macchina a stati è un errore, non un valore da sovrascrivere.</p>
     *
     * @param lines righe dell'ordine con le quantità ricevute già aggiornate
     * @throws InvalidStateTransitionException se l'adempimento non può tornare indietro
     */
    public void refreshFulfillment(List<PurchaseOrderLine> lines) {
        FulfillmentStatus target = FulfillmentStatus.derive(
                lines.stream().map(PurchaseOrderLine::getQuantityOrdered).toList(),
                lines.stream().map(PurchaseOrderLine::getQuantityReceived).toList());
        if (target == fulfillmentStatus) {
            return;
        }
        if (!fulfillmentStatus.canTransitionTo(target)) {
            throw new InvalidStateTransitionException("l'ordine " + number, fulfillmentStatus, target);
        }
        fulfillmentStatus = target;
    }

    /**
     * Verifica che la macchina a stati ammetta il passaggio a {@code target}.
     *
     * @param target stato di destinazione
     * @throws InvalidStateTransitionException se il passaggio non è ammesso
     */
    public void requireTransitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStateTransitionException("l'ordine " + number, status, target);
        }
    }
}
