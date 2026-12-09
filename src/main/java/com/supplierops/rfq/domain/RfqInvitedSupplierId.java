package com.supplierops.rfq.domain;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Chiave composta dell'elenco dei destinatari: richiesta di offerta e fornitore.
 *
 * <p>Il modello non prevede un identificativo proprio per una riga di elenco: la coppia è già
 * univoca e il database la usa come chiave primaria. Ne segue che lo stesso fornitore non può
 * essere invitato due volte alla stessa richiesta.</p>
 */
@Embeddable
public class RfqInvitedSupplierId implements Serializable {

    @Column(name = "rfq_id", nullable = false)
    private UUID rfqId;

    @Column(name = "supplier_id", nullable = false)
    private UUID supplierId;

    /** Costruttore richiesto da JPA. */
    protected RfqInvitedSupplierId() {
    }

    public RfqInvitedSupplierId(UUID rfqId, UUID supplierId) {
        this.rfqId = Objects.requireNonNull(rfqId, "rfqId");
        this.supplierId = Objects.requireNonNull(supplierId, "supplierId");
    }

    public UUID getRfqId() {
        return rfqId;
    }

    public UUID getSupplierId() {
        return supplierId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RfqInvitedSupplierId that)) {
            return false;
        }
        return rfqId.equals(that.rfqId) && supplierId.equals(that.supplierId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rfqId, supplierId);
    }
}
