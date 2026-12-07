package com.supplierops.common.config;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.TemporalAccessor;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Audit automatico delle entity: {@code createdAt}/{@code updatedAt} e
 * {@code createdBy}/{@code updatedBy}, valorizzati da Spring Data JPA.
 *
 * <p>L'auditor è ricavato dal token autenticato: il {@code sub} del JWT è l'id dell'utente. Se non
 * c'è autenticazione (bootstrap dell'amministratore, test che preparano i dati) l'auditor è vuoto
 * e le colonne restano {@code null}: è il caso per cui {@code created_by} è nullabile.</p>
 *
 * <p>Il {@link DateTimeProvider} usa il {@link Clock} dell'applicazione invece dell'orologio di
 * sistema implicito, così i test possono controllare il tempo se serve.</p>
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware", dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaAuditingConfig {

    @Bean
    AuditorAware<UUID> auditorAware() {
        return () -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()
                    || !(authentication.getPrincipal() instanceof Jwt jwt)) {
                return Optional.empty();
            }
            return Optional.of(UUID.fromString(jwt.getSubject()));
        };
    }

    @Bean
    DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.<TemporalAccessor>of(Instant.now(clock));
    }
}
