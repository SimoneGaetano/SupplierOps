package com.supplierops.user.dto;

/**
 * Aggiornamento parziale delle preferenze utente: i campi assenti restano come sono e la prima
 * modifica crea la riga (upsert).
 *
 * <p>{@code theme} accetta {@code LIGHT}, {@code DARK} o {@code SYSTEM}; {@code defaultPageSize}
 * accetta {@code 10}, {@code 20} o {@code 50}. I valori sono verificati nel service, che risponde
 * con lo stesso {@code 400 validation_failed} e gli errori per campo della Bean Validation.</p>
 */
public record UpdatePreferencesRequest(
        String theme,
        Boolean sidebarCollapsed,
        Integer defaultPageSize
) {
}
