package com.supplierops.rfq.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.domain.RfqStatus;

/**
 * Accesso alle richieste di offerta.
 *
 * <p>Due query con parametri opzionali coprono tutti i casi:</p>
 * <ul>
 *   <li>{@link #search} per l'elenco: testo su numero e titolo, filtro di stato e filtro di
 *       ambito. L'ambito è <strong>dentro la query</strong> e non un controllo dopo il
 *       caricamento: così un buyer non può distinguere "non esiste" da "non è tua";</li>
 *   <li>{@link #findForActor} per il dettaglio e per ogni operazione sul singolo documento, con
 *       la stessa regola di ambito, quindi un id fuori ambito diventa un 404.</li>
 * </ul>
 *
 * <p>{@link #nextNumber()} legge il progressivo dalla sequence: il numero leggibile non si ottiene
 * contando le righe esistenti, che sarebbe soggetto a corse e a riuso di valori cancellati.</p>
 */
public interface RfqRepository extends JpaRepository<Rfq, UUID> {

    @Query("""
            select r from Rfq r
             where (:q is null or lower(r.number) like :q escape '!' or lower(r.title) like :q escape '!')
               and (:status is null or r.status = :status)
               and (:ownerId is null or r.createdBy = :ownerId)
            """)
    Page<Rfq> search(@Param("q") String q, @Param("status") RfqStatus status,
                     @Param("ownerId") UUID ownerId, Pageable pageable);

    /** {@code ownerId} nullo significa "tutte": la decisione spetta al service, non al chiamante. */
    @Query("""
            select r from Rfq r
             where r.id = :id
               and (:ownerId is null or r.createdBy = :ownerId)
            """)
    Optional<Rfq> findForActor(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    /** Progressivo del numero leggibile; i valori consumati non vengono riutilizzati. */
    @Query(value = "select nextval('rfq_number_sequence')", nativeQuery = true)
    long nextNumber();

    /**
     * Richiesta per numero leggibile. Il numero è unico e generato dal server, quindi identifica il
     * documento quanto l'identificativo; serve all'endpoint di intake, che dal documento riceve
     * solo il numero.
     */
    Optional<Rfq> findByNumber(String number);

    /**
     * Prima richiesta con questo titolo, senza distinzione di maiuscole.
     *
     * <p>Serve alla verifica di idempotenza del seeder dimostrativo: il titolo è un marcatore
     * univoco, non una chiave di dominio. Nessun endpoint applicativo usa questo metodo.</p>
     */
    Optional<Rfq> findFirstByTitleIgnoreCase(String title);
}
