package com.supplierops.common.pagination;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * Risposta paginata dell'API.
 *
 * <p>Il tipo {@code Page} di Spring Data non esce mai dal livello web: il JSON ha una forma
 * stabile e documentabile, indipendente dalla versione del framework. {@code page} è 0-based,
 * {@code size} è la dimensione richiesta e {@code totalPages} è calcolato su {@code totalElements}.</p>
 *
 * @param content elementi della pagina corrente
 * @param page indice della pagina (0-based)
 * @param size dimensione della pagina
 * @param totalElements numero totale di elementi
 * @param totalPages numero totale di pagine
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
