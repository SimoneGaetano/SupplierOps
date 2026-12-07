package com.supplierops.common.pagination;

import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.supplierops.common.error.InvalidRequestException;

/**
 * Costruzione validata del {@link Pageable} dai parametri {@code ?page&size&sort}.
 *
 * <p>La whitelist delle proprietà ordinabili è indispensabile: passare al repository un campo
 * arbitrario produce un errore del framework (o, peggio, espone dettagli interni). La dimensione
 * massima è fissata a 100 come da convenzioni API del progetto.</p>
 *
 * <p>Formato accettato per {@code sort}: {@code campo,asc} oppure {@code campo,desc}. Quando il
 * parametro è assente si applica il default della risorsa ({@code defaultSort}), che deve comunque
 * rispettare la whitelist: ogni risorsa ha un ordinamento naturale diverso (utenti per email,
 * fornitori per nome, prodotti per SKU).</p>
 */
public final class PageRequests {

    public static final int MAX_SIZE = 100;

    private PageRequests() {
    }

    public static Pageable from(int page, int size, String sort, String defaultSort,
                               Set<String> sortableProperties) {
        if (page < 0) {
            throw new InvalidRequestException("page", "La pagina deve essere maggiore o uguale a 0");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidRequestException("size", "La dimensione deve essere tra 1 e " + MAX_SIZE);
        }
        String requested = sort == null || sort.isBlank() ? defaultSort : sort;
        String[] parts = requested.split(",");
        if (parts.length > 2) {
            throw new InvalidRequestException("sort", "Formato atteso: campo,asc oppure campo,desc");
        }
        String property = parts[0].trim();
        if (!sortableProperties.contains(property)) {
            throw new InvalidRequestException("sort",
                    "Campo non ordinabile: " + property + ". Ammessi: " + String.join(", ", sortableProperties));
        }
        Sort.Direction direction = direction(parts.length == 2 ? parts[1] : "asc");
        return PageRequest.of(page, size, Sort.by(direction, property));
    }

    private static Sort.Direction direction(String value) {
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "asc" -> Sort.Direction.ASC;
            case "desc" -> Sort.Direction.DESC;
            default -> throw new InvalidRequestException("sort", "Direzione non valida: usare asc o desc");
        };
    }
}
