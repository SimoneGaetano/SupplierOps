package com.supplierops.common.security;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Attore autenticato che esegue l'operazione: identificativo e ruoli.
 *
 * <p>È il ponte fra il token e i service: il controller lo costruisce dal {@link Jwt} e lo passa
 * come parametro, così la logica di dominio non dipende dal framework di sicurezza e resta
 * verificabile senza contesto HTTP. I ruoli arrivano dal claim {@code roles} e sono gli stessi che
 * il resource server converte in authorities.</p>
 *
 * @param id identificativo dell'utente, preso dal claim {@code sub}
 * @param roles ruoli assegnati al momento dell'emissione del token
 */
public record CurrentActor(UUID id, Set<String> roles) {

    /** Costruisce l'attore dal token; un token senza ruoli produce un insieme vuoto. */
    public static CurrentActor from(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new CurrentActor(UUID.fromString(jwt.getSubject()),
                roles == null ? Set.of() : Set.copyOf(roles));
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
