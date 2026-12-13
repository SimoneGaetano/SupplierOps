package com.supplierops.order.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.order.domain.OrderStatus;
import com.supplierops.order.domain.PurchaseOrder;

import jakarta.persistence.LockModeType;

/**
 * Accesso agli ordini d'acquisto.
 *
 * <p>Le stesse scelte delle richieste di offerta e delle offerte:</p>
 * <ul>
 *   <li>l'ambito dei record sta <strong>nella query</strong> ({@code :ownerId is null or ...}): un
 *       ordine fuori ambito produce lo stesso 404 di un identificativo inesistente, quindi il buyer
 *       non può scoprire cosa esiste fuori dal suo perimetro;</li>
 *   <li>il fornitore arriva con un {@code join fetch} perché nome e stato servono in ogni
 *       rappresentazione, anche nella lista;</li>
 *   <li>{@link #nextNumber()} legge il progressivo dalla sequence: il numero leggibile non si
 *       ottiene contando le righe esistenti.</li>
 * </ul>
 *
 * <p>{@link #existsByOfferId} è la verifica preventiva del doppio ordine; il vincolo unico su
 * {@code offer_id} resta comunque l'ultima difesa nel database.</p>
 */
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {

    /** Dice se l'offerta ha già prodotto un ordine. */
    boolean existsByOfferId(UUID offerId);

    /** Ordine prodotto da un'offerta: l'unicità di {@code offer_id} rende il risultato unico. */
    Optional<PurchaseOrder> findByOfferId(UUID offerId);

    /** Elenco paginato: {@code q} cerca su numero e nome del fornitore, {@code status} filtra. */
    @Query("""
            select o from PurchaseOrder o
              join fetch o.supplier
             where (:q is null or lower(o.number) like :q escape '!'
                    or lower(o.supplier.name) like :q escape '!')
               and (:status is null or o.status = :status)
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Page<PurchaseOrder> search(@Param("q") String q, @Param("status") OrderStatus status,
                               @Param("ownerId") UUID ownerId, Pageable pageable);

    /** {@code ownerId} nullo significa "tutti": la decisione spetta al service. */
    @Query("""
            select o from PurchaseOrder o
              join fetch o.supplier s
              join fetch o.rfq r
              join fetch o.offer f
             where o.id = :id
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Optional<PurchaseOrder> findForActor(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    /**
     * Legge l'ordine bloccandone la riga fino alla fine della transazione
     * ({@code select … for update}).
     *
     * <p>Serve alla registrazione di una consegna: il limite sulle quantità è una somma, quindi non
     * è esprimibile come vincolo della singola riga e due consegne simultanee potrebbero superarlo
     * entrambe. Con il lock la seconda attende il commit della prima e legge le quantità già
     * aggiornate. Il filtro dell'ambito resta nella query, come nelle altre letture.</p>
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from PurchaseOrder o
             where o.id = :id
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Optional<PurchaseOrder> lockForActor(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    /** Progressivo del numero leggibile; i valori consumati non vengono riutilizzati. */
    @Query(value = "select nextval('purchase_order_number_sequence')", nativeQuery = true)
    long nextNumber();
}
