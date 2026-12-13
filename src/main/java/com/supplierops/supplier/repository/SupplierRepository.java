package com.supplierops.supplier.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.supplier.domain.Supplier;

/**
 * Accesso all' anagrafica fornitori.
 *
 * <p>La ricerca è una sola query con parametri opzionali: {@code q} filtra su nome e partita IVA
 * (confronto case-insensitive con {@code like %valore%}), {@code active} filtra lo stato. Un
 * parametro assente — passato come {@code null} — non restringe il risultato, così non servono
 * quattro metodi diversi per le combinazioni dei filtri.</p>
 *
 * <p>Il termine arriva già pronto da {@code SearchTerm}, che rende letterali i caratteri jolly
 * digitati dall'utente: {@code escape '!'} nella query è la controparte di quell'escaping.</p>
 */
public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

    boolean existsByVatNumber(String vatNumber);

    /** Fornitore per partita IVA normalizzata: serve alla verifica di idempotenza del seeder. */
    Optional<Supplier> findByVatNumber(String vatNumber);

    /** Usato in modifica: la partita IVA può restare quella attuale senza entrare in conflitto con sé stessa. */
    boolean existsByVatNumberAndIdNot(String vatNumber, UUID id);

    @Query("""
            select s from Supplier s
             where (:q is null or lower(s.name) like :q escape '!' or lower(s.vatNumber) like :q escape '!')
               and (:active is null or s.active = :active)
            """)
    Page<Supplier> search(@Param("q") String q, @Param("active") Boolean active, Pageable pageable);
}
