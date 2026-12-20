package com.supplierops.search.repository;

/**
 * Testo delle query della ricerca globale.
 *
 * <p>Sono <strong>native query</strong> e non JPQL per due ragioni: l'ordinamento confronta il
 * testo con {@code like … escape '!'} dentro un {@code case} (per mettere davanti chi inizia con
 * il termine) e il nome del fornitore di un ordine arriva dalla stessa query con un join, senza
 * una lettura per riga. Ogni sezione ha una query di ricerca con {@code limit :limit} e una di
 * conteggio: al massimo due query per sezione, indipendentemente da quanti risultati esistono.</p>
 *
 * <p>I termini arrivano già pronti da {@code SearchTerm}: {@code :q} è {@code %testo%} e
 * {@code :prefisso} è {@code testo%}, con {@code %}, {@code _} e {@code !} resi letterali da
 * entrambe le parti. L'ambito dei documenti transazionali è applicato nella query
 * ({@code cast(:ownerId as uuid) is null or …}): il conteggio non può includere righe che
 * l'utente non può leggere.</p>
 *
 * <p>L'ordinamento di ogni sezione è lo stesso: prima chi <em>inizia</em> con il termine (in
 * qualunque campo cercato), poi chi lo contiene altrove; a parità di gruppo l'ordine è alfabetico
 * sull'etichetta o sul numero, con l'identificativo come ultimo criterio di stabilità. Senza il
 * {@code case} iniziale l'ordine sarebbe quello del database, che non è garantito; senza i
 * criteri successivi due richieste uguali potrebbero rispondere in ordine diverso.</p>
 */
final class SearchQueries {

    private SearchQueries() {
    }

    /** Fornitori per nome e partita IVA; il testo secondario è la P.IVA. */
    static final String SUPPLIERS = """
            select s.id as "id",
                   s.name as "label",
                   s.vat_number as "detail",
                   case when s.active then 'ACTIVE' else 'INACTIVE' end as "status"
              from supplier s
             where (lower(s.name) like :q escape '!'
                    or lower(s.vat_number) like :q escape '!')
             order by case when lower(s.name) like :prefix escape '!'
                                or lower(s.vat_number) like :prefix escape '!'
                           then 0 else 1 end,
                      lower(s.name) asc,
                      s.id asc
             limit :limit
            """;

    static final String SUPPLIERS_COUNT = """
            select count(*)
              from supplier s
             where (lower(s.name) like :q escape '!'
                    or lower(s.vat_number) like :q escape '!')
            """;

    /** Prodotti per SKU e nome; il testo secondario è lo SKU. */
    static final String PRODUCTS = """
            select p.id as "id",
                   p.name as "label",
                   p.sku as "detail",
                   case when p.active then 'ACTIVE' else 'INACTIVE' end as "status"
              from product p
             where (lower(p.sku) like :q escape '!'
                    or lower(p.name) like :q escape '!')
             order by case when lower(p.sku) like :prefix escape '!'
                                or lower(p.name) like :prefix escape '!'
                           then 0 else 1 end,
                      lower(p.name) asc,
                      p.id asc
             limit :limit
            """;

    static final String PRODUCTS_COUNT = """
            select count(*)
              from product p
             where (lower(p.sku) like :q escape '!'
                    or lower(p.name) like :q escape '!')
            """;

    /** Richieste di offerta per numero e titolo, nell'ambito del creatore quando richiesto. */
    static final String RFQS = """
            select r.id as "id",
                   r.number as "label",
                   r.title as "detail",
                   r.status as "status"
              from rfq r
             where (lower(r.number) like :q escape '!'
                    or lower(r.title) like :q escape '!')
               and (cast(:ownerId as uuid) is null or r.created_by = cast(:ownerId as uuid))
             order by case when lower(r.number) like :prefix escape '!'
                                or lower(r.title) like :prefix escape '!'
                           then 0 else 1 end,
                      lower(r.number) asc,
                      r.id asc
             limit :limit
            """;

    static final String RFQS_COUNT = """
            select count(*)
              from rfq r
             where (lower(r.number) like :q escape '!'
                    or lower(r.title) like :q escape '!')
               and (cast(:ownerId as uuid) is null or r.created_by = cast(:ownerId as uuid))
            """;

    /**
     * Ordini per numero e nome del fornitore: il nome arriva dal join, quindi la voce si compone
     * senza altre letture. L'ambito è quello dell'ordine.
     */
    static final String ORDERS = """
            select o.id as "id",
                   o.number as "label",
                   s.name as "detail",
                   o.status as "status"
              from purchase_order o
              join supplier s on s.id = o.supplier_id
             where (lower(o.number) like :q escape '!'
                    or lower(s.name) like :q escape '!')
               and (cast(:ownerId as uuid) is null or o.created_by = cast(:ownerId as uuid))
             order by case when lower(o.number) like :prefix escape '!'
                                or lower(s.name) like :prefix escape '!'
                           then 0 else 1 end,
                      lower(o.number) asc,
                      o.id asc
             limit :limit
            """;

    static final String ORDERS_COUNT = """
            select count(*)
              from purchase_order o
              join supplier s on s.id = o.supplier_id
             where (lower(o.number) like :q escape '!'
                    or lower(s.name) like :q escape '!')
               and (cast(:ownerId as uuid) is null or o.created_by = cast(:ownerId as uuid))
            """;

    /**
     * Incidenti per descrizione e nota di risoluzione; l'ambito è quello dell'ordine a cui
     * appartengono. La nota è nulla finché l'incidente è aperto: {@code lower(null) like …}
     * vale {@code null}, quindi la riga resta trovabile dalla descrizione e il dettaglio della
     * voce resta assente.
     */
    static final String INCIDENTS = """
            select i.id as "id",
                   i.description as "label",
                   i.resolution_note as "detail",
                   i.status as "status"
              from incident i
              join purchase_order o on o.id = i.purchase_order_id
             where (lower(i.description) like :q escape '!'
                    or lower(i.resolution_note) like :q escape '!')
               and (cast(:ownerId as uuid) is null or o.created_by = cast(:ownerId as uuid))
             order by case when lower(i.description) like :prefix escape '!'
                                or lower(i.resolution_note) like :prefix escape '!'
                           then 0 else 1 end,
                      lower(i.description) asc,
                      i.id asc
             limit :limit
            """;

    static final String INCIDENTS_COUNT = """
            select count(*)
              from incident i
              join purchase_order o on o.id = i.purchase_order_id
             where (lower(i.description) like :q escape '!'
                    or lower(i.resolution_note) like :q escape '!')
               and (cast(:ownerId as uuid) is null or o.created_by = cast(:ownerId as uuid))
            """;
}
