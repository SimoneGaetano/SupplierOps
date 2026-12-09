package com.supplierops.rfq.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import com.supplierops.supplier.domain.Supplier;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Fornitore destinatario di una richiesta di offerta.
 *
 * <p>È una riga di elenco, non un documento: ha la chiave composta (richiesta, fornitore), la data
 * dell'invito e l'utente che l'ha creato. Non viene mai modificata, solo inserita o rimossa mentre
 * la richiesta è in bozza; per questo non ha colonne di ultima modifica.</p>
 *
 * <p>Il collegamento al fornitore è in sola lettura ({@code insertable = false}): la colonna
 * {@code supplier_id} è già scritta dalla chiave composta e la relazione serve solo a leggere nome
 * e stato senza una query in più per ogni invitato.</p>
 */
@Entity
@Table(name = "rfq_invited_supplier")
@EntityListeners(AuditingEntityListener.class)
public class RfqInvitedSupplier {

    @EmbeddedId
    private RfqInvitedSupplierId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, insertable = false, updatable = false)
    private Supplier supplier;

    @Column(name = "invited_at", nullable = false, updatable = false)
    private Instant invitedAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    /** Costruttore richiesto da JPA. */
    protected RfqInvitedSupplier() {
    }

    /**
     * @param rfqId richiesta di offerta
     * @param supplier fornitore invitato, già verificato dal service
     * @param invitedAt istante dell'invito
     */
    public RfqInvitedSupplier(UUID rfqId, Supplier supplier, Instant invitedAt) {
        this.id = new RfqInvitedSupplierId(rfqId,
                Objects.requireNonNull(supplier, "supplier").getId());
        this.supplier = supplier;
        this.invitedAt = Objects.requireNonNull(invitedAt, "invitedAt");
    }

    public RfqInvitedSupplierId getId() {
        return id;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public Instant getInvitedAt() {
        return invitedAt;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }
}
