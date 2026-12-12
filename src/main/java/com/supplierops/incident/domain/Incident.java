package com.supplierops.incident.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.supplierops.common.error.InvalidStateTransitionException;
import com.supplierops.common.persistence.AuditableEntity;
import com.supplierops.delivery.domain.Delivery;
import com.supplierops.delivery.domain.DeliveryLine;
import com.supplierops.order.domain.PurchaseOrder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Contestazione collegata a un ordine e, quando serve, a una consegna o a una riga di consegna.
 *
 * <p>L'incidente <strong>non tocca le quantità</strong> né lo stato di adempimento: documenta un
 * problema, non corregge un dato. La merce danneggiata risulta comunque consegnata, perché è
 * arrivata; chi legge l'ordine deve guardare gli incidenti aperti per sapere che una parte non è
 * utilizzabile. Tenere separati i due processi evita di dover distinguere, su ogni riga,
 * "consegnato" da "accettato": quella distinzione servirà con resi e note di credito, che in v1 non
 * esistono.</p>
 *
 * <p>La chiusura ({@link #resolve} o {@link #reject}) richiede una nota: una contestazione chiusa
 * senza spiegazione non dice cosa è successo. Lo stato e i campi di esito sono coerenti per
 * costruzione, e il database lo impone con {@code ck_incident_closed}.</p>
 */
@Entity
@Table(name = "incident")
public class Incident extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_id")
    private Delivery delivery;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_line_id")
    private DeliveryLine deliveryLine;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private IncidentType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private IncidentStatus status;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "opened_by", nullable = false)
    private UUID openedBy;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolution_note", length = 1000)
    private String resolutionNote;

    /** Costruttore richiesto da JPA. */
    protected Incident() {
    }


    /**
     * Apre una contestazione.
     *
     * <p>Lo stato iniziale non è un parametro: un incidente nasce sempre aperto, e chi lo registra
     * non può dichiararlo già chiuso saltando la nota.</p>
     *
     * @param purchaseOrder ordine contestato, già verificato dal service
     * @param delivery consegna a cui si riferisce, oppure {@code null}
     * @param deliveryLine riga di consegna a cui si riferisce, oppure {@code null}
     * @param type natura del problema
     * @param description testo della contestazione, non vuoto
     * @param openedBy utente autenticato che l'ha aperta
     * @param openedAt istante di apertura, letto dall'orologio dell'applicazione
     */
    public Incident(PurchaseOrder purchaseOrder, Delivery delivery, DeliveryLine deliveryLine,
                    IncidentType type, String description, UUID openedBy, Instant openedAt) {
        this.purchaseOrder = Objects.requireNonNull(purchaseOrder, "purchaseOrder");
        this.delivery = delivery;
        this.deliveryLine = deliveryLine;
        this.type = Objects.requireNonNull(type, "type");
        this.description = Objects.requireNonNull(description, "description");
        this.openedBy = Objects.requireNonNull(openedBy, "openedBy");
        this.openedAt = Objects.requireNonNull(openedAt, "openedAt");
        this.status = IncidentStatus.OPEN;
    }

    public PurchaseOrder getPurchaseOrder() {
        return purchaseOrder;
    }

    public Delivery getDelivery() {
        return delivery;
    }

    public DeliveryLine getDeliveryLine() {
        return deliveryLine;
    }

    public IncidentType getType() {
        return type;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public String getDescription() {
        return description;
    }

    public UUID getOpenedBy() {
        return openedBy;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    public UUID getResolvedBy() {
        return resolvedBy;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    /**
     * Chiude la contestazione dichiarandola risolta.
     *
     * @param note spiegazione della chiusura, già validata dal service
     * @param actorId utente che chiude
     * @param now istante della chiusura
     * @throws InvalidStateTransitionException se l'incidente non è aperto
     */
    public void resolve(String note, UUID actorId, Instant now) {
        close(IncidentStatus.RESOLVED, note, actorId, now);
    }

    /**
     * Chiude la contestazione dichiarandola respinta.
     *
     * @param note spiegazione della chiusura, già validata dal service
     * @param actorId utente che chiude
     * @param now istante della chiusura
     * @throws InvalidStateTransitionException se l'incidente non è aperto
     */
    public void reject(String note, UUID actorId, Instant now) {
        close(IncidentStatus.REJECTED, note, actorId, now);
    }

    /**
     * Verifica che la macchina a stati ammetta il passaggio a {@code target}.
     *
     * @param target stato di destinazione
     * @throws InvalidStateTransitionException se il passaggio non è ammesso
     */
    public void requireTransitionTo(IncidentStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStateTransitionException("l'incidente " + getId(), status, target);
        }
    }

    /**
     * Chiude l'incidente in uno dei due esiti possibili.
     *
     * <p>I tre campi di esito si scrivono insieme o non si scrivono affatto: stato, chi ha chiuso e
     * quando. La nota non è facoltativa perché è l'unica informazione che spiega la decisione.</p>
     */
    private void close(IncidentStatus target, String note, UUID actorId, Instant now) {
        requireTransitionTo(target);
        this.status = target;
        this.resolutionNote = Objects.requireNonNull(note, "note");
        this.resolvedBy = Objects.requireNonNull(actorId, "actorId");
        this.resolvedAt = Objects.requireNonNull(now, "now");
    }
}
