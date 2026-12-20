package com.supplierops.catalog.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.catalog.domain.Product;
import com.supplierops.catalog.domain.UnitOfMeasure;

/**
 * Accesso al catalogo prodotti.
 *
 * <p>Una sola query con parametri opzionali copre ricerca per testo (nome o SKU) e filtri su stato
 * e unità di misura: un parametro {@code null} non restringe il risultato. Il termine di ricerca
 * arriva già pronto da {@code SearchTerm}, che rende letterali i caratteri jolly; {@code escape '!'}
 * è la controparte di quell'escaping.</p>
 */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    /** SKU unico senza distinzione di maiuscole: copre anche eventuali codici storici in minuscolo. */
    boolean existsBySkuIgnoreCase(String sku);

    /** Prodotto per SKU: serve alla verifica di idempotenza del seeder. */
    Optional<Product> findBySkuIgnoreCase(String sku);

    /** Usato in modifica: lo SKU può restare quello attuale senza entrare in conflitto con sé stesso. */
    boolean existsBySkuIgnoreCaseAndIdNot(String sku, UUID id);

    @Query("""
            select p from Product p
             where (:q is null or lower(p.name) like :q escape '!' or lower(p.sku) like :q escape '!')
               and (:active is null or p.active = :active)
               and (:unitOfMeasure is null or p.unitOfMeasure = :unitOfMeasure)
            """)
    Page<Product> search(@Param("q") String q, @Param("active") Boolean active,
                         @Param("unitOfMeasure") UnitOfMeasure unitOfMeasure, Pageable pageable);
}
