package com.supplierops.intake.web;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import com.supplierops.common.error.ProblemResponseWriter;
import com.supplierops.intake.service.IntakeProperties;

/**
 * Registrazione della guardia dell'endpoint di intake.
 *
 * <p>Il filtro è registrato come filtro servlet, non dentro la catena di Spring Security: la
 * chiave dell'intake è l'unica credenziale dell'endpoint e non deve passare per il meccanismo dei
 * token utente. L'ordine lo mette davanti alla catena di sicurezza, così una chiamata senza chiave
 * viene rifiutata prima di qualsiasi altro lavoro; l'URL pattern limita il filtro al solo
 * percorso di intake, perché la chiave non deve valere altrove.</p>
 *
 * <p>Le proprietà dell'endpoint si abilitano qui: l'endpoint può restare spento ({@code 503}) senza
 * impedire l'avvio dell'applicazione, che è la condizione per cui il core funziona anche senza
 * questa estensione.</p>
 */
@Configuration
@EnableConfigurationProperties(IntakeProperties.class)
public class IntakeWebConfig {

    /**
     * Filtro di intake, davanti alla catena di sicurezza e limitato al percorso dell'endpoint.
     */
    @Bean
    FilterRegistrationBean<IntakeSecurityFilter> intakeSecurityFilter(IntakeProperties properties,
                                                                     ProblemResponseWriter responseWriter,
                                                                     Clock clock) {
        FilterRegistrationBean<IntakeSecurityFilter> registration = new FilterRegistrationBean<>(
                new IntakeSecurityFilter(properties, responseWriter, clock));
        registration.setName("intakeSecurityFilter");
        registration.addUrlPatterns(IntakeSecurityFilter.INTAKE_PATH);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}
