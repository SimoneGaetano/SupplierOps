package com.supplierops.search.service;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.search.SearchTerm;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.security.RecordScope;
import com.supplierops.search.dto.SearchItemResponse;
import com.supplierops.search.dto.SearchKind;
import com.supplierops.search.dto.SearchResponse;
import com.supplierops.search.dto.SearchSectionResponse;
import com.supplierops.search.repository.SearchItemProjection;
import com.supplierops.search.repository.SearchRepository;

/**
 * Ricerca globale: una chiamata, cinque sezioni, nessuna AI.
 *
 * <p>Il service valida il termine ({@code q} obbligatoria, fra 1 e 100 caratteri dopo il trim) e
 * l'elenco delle sezioni richieste, poi interroga il repository <strong>solo per le sezioni
 * chieste</strong>: ciascuna costa una query di ricerca (al massimo cinque voci) più una di
 * conteggio. Le sezioni non richieste tornano vuote, non assenti, così la forma della risposta
 * resta sempre la stessa.</p>
 *
 * <p>La visibilità non cambia: fornitori e prodotti sono anagrafiche condivise; richieste,
 * ordini e incidenti seguono la stessa regola delle rispettive liste
 * ({@link RecordScope#ownerId(CurrentActor)} passato alla query). Il conteggio usa lo stesso
 * filtro della ricerca: un totale che includesse record fuori ambito rivelerebbe che esistono.</p>
 *
 * <p>Il termine arriva a {@link SearchTerm}, che lo porta in minuscolo e rende letterali
 * {@code %}, {@code _} e {@code !}; qui non si concatena mai l'input nella query. Anche una sola
 * lettera è un termine valido: la barra di ricerca del frontend cerca già dal primo carattere,
 * mentre il limite superiore resta a 100 per non mandare in {@code ILIKE} un testo arbitrario.</p>
 */
@Service
public class SearchService {

    /** Voci restituite al massimo per sezione: una barra di ricerca mostra i primi risultati. */
    static final int MAX_ITEMS = 5;

    /** Lunghezza minima del termine dopo il trim: una lettera sola basta. */
    static final int MIN_QUERY_LENGTH = 1;

    /** Lunghezza massima del termine dopo il trim. */
    static final int MAX_QUERY_LENGTH = 100;

    private final SearchRepository searchRepository;

    public SearchService(SearchRepository searchRepository) {
        this.searchRepository = searchRepository;
    }

    /**
     * Esegue la ricerca e raggruppa i risultati per sezione.
     *
     * @param q testo cercato, obbligatorio; viene ripulito dagli spazi esterni
     * @param types sezioni da cercare (nomi separati da virgola o ripetuti); assente o vuoto
     *     significa tutte
     * @param actor utente autenticato, da cui dipende l'ambito dei documenti transazionali
     * @return le cinque sezioni, ognuna con al massimo cinque voci e il conteggio completo
     * @throws InvalidRequestException se {@code q} manca, è troppo corta o troppo lunga, oppure
     *     se {@code types} contiene un nome che non è una sezione
     */
    @Transactional(readOnly = true)
    public SearchResponse search(String q, List<String> types, CurrentActor actor) {
        String term = validatedTerm(q);
        Set<SearchSection> sections = requestedSections(types);
        String like = SearchTerm.like(term);
        String prefix = SearchTerm.prefix(term);
        UUID ownerId = RecordScope.ownerId(actor);
        String owner = ownerId == null ? null : ownerId.toString();

        SearchSectionResponse suppliers = sections.contains(SearchSection.SUPPLIERS)
                ? section(SearchKind.SUPPLIER,
                        searchRepository.searchSuppliers(like, prefix, MAX_ITEMS),
                        searchRepository.countSuppliers(like))
                : empty();
        SearchSectionResponse products = sections.contains(SearchSection.PRODUCTS)
                ? section(SearchKind.PRODUCT,
                        searchRepository.searchProducts(like, prefix, MAX_ITEMS),
                        searchRepository.countProducts(like))
                : empty();
        SearchSectionResponse rfqs = sections.contains(SearchSection.RFQS)
                ? section(SearchKind.RFQ,
                        searchRepository.searchRfqs(like, prefix, owner, MAX_ITEMS),
                        searchRepository.countRfqs(like, owner))
                : empty();
        SearchSectionResponse orders = sections.contains(SearchSection.ORDERS)
                ? section(SearchKind.ORDER,
                        searchRepository.searchOrders(like, prefix, owner, MAX_ITEMS),
                        searchRepository.countOrders(like, owner))
                : empty();
        SearchSectionResponse incidents = sections.contains(SearchSection.INCIDENTS)
                ? section(SearchKind.INCIDENT,
                        searchRepository.searchIncidents(like, prefix, owner, MAX_ITEMS),
                        searchRepository.countIncidents(like, owner))
                : empty();
        return new SearchResponse(term, suppliers, products, rfqs, orders, incidents);
    }

    /** Termine ripulito e validato: 1–100 caratteri dopo il trim. */
    private static String validatedTerm(String q) {
        if (q == null || q.isBlank()) {
            throw new InvalidRequestException("q",
                    "Il parametro q è obbligatorio e non può essere vuoto");
        }
        String term = q.trim();
        if (term.length() < MIN_QUERY_LENGTH) {
            throw new InvalidRequestException("q",
                    "Il parametro q deve contenere almeno 1 carattere");
        }
        if (term.length() > MAX_QUERY_LENGTH) {
            throw new InvalidRequestException("q",
                    "Il parametro q non può superare 100 caratteri");
        }
        return term;
    }

    /**
     * Sezioni richieste: tutte se {@code types} manca o è vuoto; altrimenti solo quelle nominate.
     * Un nome sconosciuto è un errore di richiesta, non una sezione ignorata in silenzio: un
     * client che scrive {@code types=rfq} invece di {@code rfqs} riceverebbe altrimenti una
     * risposta vuota senza capire perché.
     */
    private static Set<SearchSection> requestedSections(List<String> types) {
        if (types == null || types.isEmpty()) {
            return EnumSet.allOf(SearchSection.class);
        }
        Set<SearchSection> selected = EnumSet.noneOf(SearchSection.class);
        List<String> unknown = new ArrayList<>();
        for (String value : types) {
            if (value == null) {
                continue;
            }
            for (String token : value.split(",")) {
                String key = token.trim().toLowerCase(Locale.ROOT);
                if (key.isEmpty()) {
                    continue;
                }
                Optional<SearchSection> section = SearchSection.fromKey(key);
                if (section.isPresent()) {
                    selected.add(section.get());
                } else {
                    unknown.add(key);
                }
            }
        }
        if (!unknown.isEmpty()) {
            throw new InvalidRequestException("types",
                    "Valori ammessi: suppliers, products, rfqs, orders, incidents");
        }
        return selected.isEmpty() ? EnumSet.allOf(SearchSection.class) : selected;
    }

    /** Assembla una sezione: le righe della query diventano voci con il tipo della sezione. */
    private static SearchSectionResponse section(SearchKind kind,
                                                 List<SearchItemProjection> rows, long total) {
        List<SearchItemResponse> items = rows.stream()
                .map(row -> new SearchItemResponse(row.getId(), kind, row.getLabel(),
                        row.getDetail(), row.getStatus()))
                .toList();
        return new SearchSectionResponse(items, total);
    }

    /** Sezione non richiesta: presente nella risposta, vuota, senza interrogare il database. */
    private static SearchSectionResponse empty() {
        return new SearchSectionResponse(List.of(), 0L);
    }
}
