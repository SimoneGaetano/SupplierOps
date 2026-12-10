package com.supplierops.order.domain;

import java.math.BigDecimal;
import java.util.Objects;

import com.supplierops.catalog.domain.Product;
import com.supplierops.catalog.domain.UnitOfMeasure;
import com.supplierops.common.persistence.AuditableEntity;
import com.supplierops.offer.domain.OfferLine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Riga di un ordine: copia dei valori commerciali dell'offerta al momento della creazione.
 *
 * <p>Descrizione, unità di misura e prezzo sono <strong>snapshot</strong>: se domani il catalogo
 * rinomina il prodotto o l'offerta cambia prezzo, l'ordine continua a dire ciò che è stato ordinato.
 * È la differenza fra un documento e una vista: l'ordine è un impegno, non una proiezione dei dati
 * correnti.</p>
 *
 * <p>La quantità ordinata viene dalla riga della richiesta di offerta (la base quantitativa è una
 * sola per tutte le offerte), mentre {@code quantity_received} è cumulativa e nasce a zero. La riga
 * non viene mai modificata: le consegne incrementano solo la quantità ricevuta, entro il limite
 * ordinato.</p>
 */
@Entity
@Table(name = "purchase_order_line")
public class PurchaseOrderLine extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_line_id", nullable = false)
    private OfferLine offerLine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "description_snapshot", nullable = false, length = 300)
    private String descriptionSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_of_measure_snapshot", nullable = false, length = 20)
    private UnitOfMeasure unitOfMeasureSnapshot;

    @Column(name = "unit_price_snapshot", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPriceSnapshot;

    @Column(name = "quantity_ordered", nullable = false, precision = 18, scale = 4)
    private BigDecimal quantityOrdered;

    @Column(name = "line_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "quantity_received", nullable = false, precision = 18, scale = 4)
    private BigDecimal quantityReceived;

    /** Costruttore richiesto da JPA. */
    protected PurchaseOrderLine() {
    }

    /**
     * Copia i valori commerciali dell'offerta nella riga d'ordine.
     *
     * @param purchaseOrder ordine di appartenenza
     * @param offerLine riga dell'offerta da cui provengono prezzo e riferimento
     * @param product prodotto ordinato, per lo snapshot descrittivo e per i riferimenti
     * @param descriptionSnapshot descrizione al momento della creazione
     * @param unitOfMeasureSnapshot unità di misura al momento della creazione
     * @param unitPriceSnapshot prezzo unitario al momento della creazione
     * @param quantityOrdered quantità ordinata, presa dalla riga della richiesta di offerta
     * @param lineTotal importo della riga, calcolato dal service
     */
    public PurchaseOrderLine(PurchaseOrder purchaseOrder, OfferLine offerLine, Product product,
                             String descriptionSnapshot, UnitOfMeasure unitOfMeasureSnapshot,
                             BigDecimal unitPriceSnapshot, BigDecimal quantityOrdered,
                             BigDecimal lineTotal) {
        this.purchaseOrder = Objects.requireNonNull(purchaseOrder, "purchaseOrder");
        this.offerLine = Objects.requireNonNull(offerLine, "offerLine");
        this.product = Objects.requireNonNull(product, "product");
        this.descriptionSnapshot = Objects.requireNonNull(descriptionSnapshot, "descriptionSnapshot");
        this.unitOfMeasureSnapshot =
                Objects.requireNonNull(unitOfMeasureSnapshot, "unitOfMeasureSnapshot");
        this.unitPriceSnapshot = Objects.requireNonNull(unitPriceSnapshot, "unitPriceSnapshot");
        this.quantityOrdered = Objects.requireNonNull(quantityOrdered, "quantityOrdered");
        this.lineTotal = Objects.requireNonNull(lineTotal, "lineTotal");
        // La quantità ricevuta nasce a zero: la scriverà la registrazione delle consegne.
        this.quantityReceived = BigDecimal.ZERO.setScale(4);
    }

    public PurchaseOrder getPurchaseOrder() {
        return purchaseOrder;
    }

    public OfferLine getOfferLine() {
        return offerLine;
    }

    public Product getProduct() {
        return product;
    }

    public String getDescriptionSnapshot() {
        return descriptionSnapshot;
    }

    public UnitOfMeasure getUnitOfMeasureSnapshot() {
        return unitOfMeasureSnapshot;
    }

    public BigDecimal getUnitPriceSnapshot() {
        return unitPriceSnapshot;
    }

    public BigDecimal getQuantityOrdered() {
        return quantityOrdered;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public BigDecimal getQuantityReceived() {
        return quantityReceived;
    }
}
