package com.supplierops.user.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.user.domain.UserPreferences;
import com.supplierops.user.domain.UserTheme;
import com.supplierops.user.dto.UpdatePreferencesRequest;
import com.supplierops.user.dto.UserPreferencesResponse;
import com.supplierops.user.repository.UserPreferencesRepository;

/**
 * Preferenze dell'utente autenticato: lettura con valori di default e aggiornamento parziale.
 *
 * <p>Gli utenti preesistenti non hanno una riga in {@code user_preferences}: la lettura risponde
 * con i default (tema «sistema», barra espansa, 10 righe per pagina) senza scrivere nulla, e la
 * prima modifica crea la riga. I valori ammessi sono verificati qui, con lo stesso
 * {@code 400 validation_failed} e gli errori per campo degli altri DTO.</p>
 */
@Service
public class UserPreferencesService {

    /** Tema iniziale: segue il sistema operativo, come il client senza preferenze salvate. */
    public static final UserTheme DEFAULT_THEME = UserTheme.SYSTEM;

    /** La barra laterale parte espansa. */
    public static final boolean DEFAULT_SIDEBAR_COLLAPSED = false;

    /** Dimensione di pagina iniziale degli elenchi: è quella già usata dalle pagine elenco. */
    public static final int DEFAULT_PAGE_SIZE = 10;

    /** Le tre misure ammesse per gli elenchi: le stesse usate dalle pagine. */
    static final Set<Integer> ALLOWED_PAGE_SIZES = Set.of(10, 20, 50);

    private final UserPreferencesRepository repository;

    public UserPreferencesService(UserPreferencesRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public UserPreferencesResponse get(UUID userId) {
        return repository.findByUserId(userId)
                .map(UserPreferencesService::toResponse)
                .orElseGet(UserPreferencesService::defaults);
    }

    /**
     * Aggiorna solo i campi presenti. Il primo salvataggio crea la riga copiando i default per i
     * campi non indicati: un PATCH su un utente senza preferenze non perde nulla.
     */
    @Transactional
    public UserPreferencesResponse update(UUID userId, UpdatePreferencesRequest request) {
        UserTheme theme = parseTheme(request.theme());
        if (request.defaultPageSize() != null && !ALLOWED_PAGE_SIZES.contains(request.defaultPageSize())) {
            throw new InvalidRequestException("defaultPageSize", "Valori ammessi: 10, 20, 50");
        }
        UserPreferences preferences = repository.findByUserId(userId)
                .orElseGet(() -> new UserPreferences(userId, DEFAULT_THEME, DEFAULT_SIDEBAR_COLLAPSED,
                        DEFAULT_PAGE_SIZE));
        if (theme != null) {
            preferences.setTheme(theme);
        }
        if (request.sidebarCollapsed() != null) {
            preferences.setSidebarCollapsed(request.sidebarCollapsed());
        }
        if (request.defaultPageSize() != null) {
            preferences.setDefaultPageSize(request.defaultPageSize());
        }
        repository.save(preferences);
        return toResponse(preferences);
    }

    private static UserTheme parseTheme(String value) {
        if (value == null) {
            return null;
        }
        try {
            return UserTheme.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new InvalidRequestException("theme", "Valori ammessi: LIGHT, DARK, SYSTEM");
        }
    }

    private static UserPreferencesResponse toResponse(UserPreferences preferences) {
        return new UserPreferencesResponse(preferences.getTheme(), preferences.isSidebarCollapsed(),
                preferences.getDefaultPageSize());
    }

    private static UserPreferencesResponse defaults() {
        return new UserPreferencesResponse(DEFAULT_THEME, DEFAULT_SIDEBAR_COLLAPSED, DEFAULT_PAGE_SIZE);
    }
}
