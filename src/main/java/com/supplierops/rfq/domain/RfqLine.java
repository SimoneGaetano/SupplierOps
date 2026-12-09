package com.supplierops.rfq.domain;

import java.math.BigDecimal;
import java.util.Objects;

import com.supplierops.catalog.domain.Product;
import com.supplierops.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Riga di una richiesta di offerta: un prodotto e la quantità richiesta.
 *
 * <p>La riga non copia prezzi né descrizioni: il catalogo non ha prezzo e il documento descrive una
 * domanda, non un'offerta. Il prodotto è riferito per id, quindi una modifica al catalogo (nome,
 * unità di misura) si riflette sul documento finché non esiste un ordine, che invece conserva uno
 * snapshot.</p>
 *
 * <p>Lo stesso prodotto non può comparire due volte nella stessa richiesta: la regola è nel service
 * e nel vincolo {@code unique (rfq_id, product_id)}. La quantità è positiva anche nel database.</p>
 */
@Entity
@Table(name = "rfq_line")
public class RfqLine extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rfq_id", nullable = false)
    private Rfq rfq;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "quantity_requested", nullable = false, precision = 18, scale = 4)
    private BigDecimal quantityRequested;

    @Column(length = 500)
    private String note;

    /** Costruttore richiesto da JPA. */
    protected RfqLine() {
    }

    /**
     * @param rfq richiesta di offerta di appartenenza
     * @param product articolo richiesto, già verificato dal service
     * @param quantityRequested quantità richiesta, maggiore di zero
     */
    public RfqLine(Rfq rfq, Product product, BigDecimal quantityRequested) {
        this.rfq = Objects.requireNonNull(rfq, "rfq");
        this.product = Objects.requireNonNull(product, "product");
        this.quantityRequested = Objects.requireNonNull(quantityRequested, "quantityRequested");
    }

    public Rfq getRfq() {
        return rfq;
    }

    public Product getProduct() {
        return product;
    }

    public BigDecimal getQuantityRequested() {
        return quantityRequested;
    }

    public String getNote() {
        return note;
    }

    /** Nota facoltativa: la stringa vuota è già diventata {@code null} nel service. */
    public void changeNote(String note) {
        this.note = note;
    }
}
