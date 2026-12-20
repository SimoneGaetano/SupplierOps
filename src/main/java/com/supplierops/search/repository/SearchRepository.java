package com.supplierops.search.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.supplierops.supplier.domain.Supplier;

/**
 * Lettura della ricerca globale: una query di ricerca e una di conteggio per sezione.
 *
 * <p><strong>Eccezione dichiarata al confine fra moduli.</strong> Le query sono native, in sola
 * lettura, e leggono tabelle che appartengono a più moduli (fornitori, prodotti, richieste di
 * offerta, ordini, incidenti). Assemblare gli stessi risultati chiamando i moduli uno per uno
 * produrrebbe una query per riga (per esempio per il nome del fornitore di ogni ordine) o
 * richiederebbe di allargare i contratti delle liste esistenti. Il modulo {@code search} non
 * scrive nulla e non riusa repository altrui: possiede le proprie query e la propria projection.
 * Il tipo {@link Supplier} è solo la radice dichiarativa richiesta da Spring Data per
 * l'interfaccia di repository, non un'entità caricata.</p>
 *
 * <p>Il numero di query dipende dalle sezioni richieste con {@code types}, mai dal numero di
 * risultati: due per sezione (ricerca limitata più conteggio completo). L'ambito dei documenti
 * transazionali è un parametro delle query, non un filtro fatto dopo.</p>
 */
public interface SearchRepository extends Repository<Supplier, UUID> {

    @Query(value = SearchQueries.SUPPLIERS, nativeQuery = true)
    List<SearchItemProjection> searchSuppliers(@Param("q") String q, @Param("prefix") String prefix,
                                               @Param("limit") int limit);

    @Query(value = SearchQueries.SUPPLIERS_COUNT, nativeQuery = true)
    long countSuppliers(@Param("q") String q);

    @Query(value = SearchQueries.PRODUCTS, nativeQuery = true)
    List<SearchItemProjection> searchProducts(@Param("q") String q, @Param("prefix") String prefix,
                                              @Param("limit") int limit);

    @Query(value = SearchQueries.PRODUCTS_COUNT, nativeQuery = true)
    long countProducts(@Param("q") String q);

    @Query(value = SearchQueries.RFQS, nativeQuery = true)
    List<SearchItemProjection> searchRfqs(@Param("q") String q, @Param("prefix") String prefix,
                                          @Param("ownerId") String ownerId, @Param("limit") int limit);

    @Query(value = SearchQueries.RFQS_COUNT, nativeQuery = true)
    long countRfqs(@Param("q") String q, @Param("ownerId") String ownerId);

    @Query(value = SearchQueries.ORDERS, nativeQuery = true)
    List<SearchItemProjection> searchOrders(@Param("q") String q, @Param("prefix") String prefix,
                                            @Param("ownerId") String ownerId, @Param("limit") int limit);

    @Query(value = SearchQueries.ORDERS_COUNT, nativeQuery = true)
    long countOrders(@Param("q") String q, @Param("ownerId") String ownerId);

    @Query(value = SearchQueries.INCIDENTS, nativeQuery = true)
    List<SearchItemProjection> searchIncidents(@Param("q") String q, @Param("prefix") String prefix,
                                               @Param("ownerId") String ownerId,
                                               @Param("limit") int limit);

    @Query(value = SearchQueries.INCIDENTS_COUNT, nativeQuery = true)
    long countIncidents(@Param("q") String q, @Param("ownerId") String ownerId);
}
