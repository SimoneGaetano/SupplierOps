package com.supplierops.user.dto;

import com.supplierops.user.domain.UserTheme;

/**
 * Preferenze utente restituite al client. Gli utenti preesistenti senza riga in
 * {@code user_preferences} ricevono i valori di default calcolati in lettura.
 *
 * <p>{@code theme} viaggia col nome dell'enum ({@code LIGHT}, {@code DARK}, {@code SYSTEM});
 * {@code defaultPageSize} è una delle tre misure ammesse dagli elenchi (10, 20, 50).</p>
 */
public record UserPreferencesResponse(
        UserTheme theme,
        boolean sidebarCollapsed,
        int defaultPageSize
) {
}
