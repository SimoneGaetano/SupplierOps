package com.supplierops.catalog.domain;

import java.util.Objects;

import com.supplierops.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Articolo di catalogo: SKU unico, nome, descrizione e unità di misura.
 *
 * <p>A catalogo <strong>non esiste un prezzo</strong>: il prezzo vive solo nelle offerte, dove è
 * legato a una RFQ e a un fornitore. Il prodotto non si cancella, si disattiva: le righe di RFQ e
 * gli snapshot degli ordini continuano a riferirlo.</p>
 */
@Entity
@Table(name = "product")
public class Product extends AuditableEntity {

    @Column(nullable = false, length = 64)
    private String sku;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_of_measure", nullable = false, length = 20)
    private UnitOfMeasure unitOfMeasure;

    @Column(nullable = false)
    private boolean active;

    /** Costruttore richiesto da JPA. */
    protected Product() {
    }

    /**
     * @param sku codice articolo, già normalizzato dal service: spazi esterni rimossi e maiuscolo
     * @param name nome leggibile
     * @param unitOfMeasure unità di misura
     */
    public Product(String sku, String name, UnitOfMeasure unitOfMeasure) {
        this.sku = Objects.requireNonNull(sku, "sku");
        this.name = Objects.requireNonNull(name, "name");
        this.unitOfMeasure = Objects.requireNonNull(unitOfMeasure, "unitOfMeasure");
        this.active = true;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public UnitOfMeasure getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public boolean isActive() {
        return active;
    }

    public void changeSku(String sku) {
        this.sku = Objects.requireNonNull(sku, "sku");
    }

    public void rename(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public void changeDescription(String description) {
        this.description = description;
    }

    public void changeUnitOfMeasure(UnitOfMeasure unitOfMeasure) {
        this.unitOfMeasure = Objects.requireNonNull(unitOfMeasure, "unitOfMeasure");
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
