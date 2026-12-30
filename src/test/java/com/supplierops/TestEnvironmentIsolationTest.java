package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Guardia di riproducibilità: l'esito dei test non deve dipendere dalla shell di chi li esegue.
 *
 * <p>La configurazione dell'applicazione legge alcune proprietà da variabili d'ambiente
 * ({@code SUPPLIEROPS_DEMO_SEED}, {@code SUPPLIEROPS_INTAKE_API_KEY}, {@code SUPPLIEROPS_JWT_SECRET},
 * le credenziali di bootstrap, {@code SPRINGDOC_ENABLED}). Una variabile esportata nella shell
 * arrivava fino ai test e ne cambiava l'esito: con {@code SUPPLIEROPS_DEMO_SEED=true} il seeder
 * dimostrativo girava dentro gli altri test (utenti in più), senza
 * {@code SUPPLIEROPS_INTAKE_API_KEY} l'endpoint dell'intake rispondeva {@code 503} a metà suite.</p>
 *
 * <p>La difesa sono le system property di Surefire ({@code pom.xml}): hanno precedenza su
 * variabili d'ambiente e file di configurazione. Questo test non prova un comportamento di
 * dominio: verifica che quella difesa ci sia, così se qualcuno la toglie la suite se ne accorge
 * subito invece di diventare rossa solo sulla macchina sbagliata.</p>
 */
class TestEnvironmentIsolationTest {

    @Test
    void surefirePinsTheValuesThatTheShellCouldOtherwiseChange() {
        assertThat(System.getProperty("supplierops.demo.seed")).isEqualTo("false");
        assertThat(System.getProperty("supplierops.intake.api-key"))
                .isEqualTo("test-only-intake-key-0123456789");
        // Il ponte verso n8n è spento di default nei test: un URL esportato nella shell non deve
        // far partire chiamate verso un n8n vero.
        assertThat(System.getProperty("supplierops.intake.bridge.webhook-url")).isEmpty();
        // L'assistente è spento di default nei test: indirizzo e modello esportati nella shell non
        // devono far partire chiamate verso un provider AI vero durante la suite.
        assertThat(System.getProperty("supplierops.assistant.url")).isEmpty();
        assertThat(System.getProperty("supplierops.assistant.model")).isEmpty();
        assertThat(System.getProperty("supplierops.security.jwt.secret"))
                .isEqualTo("test-only-jwt-secret-0123456789abcdef");
        assertThat(System.getProperty("supplierops.bootstrap.admin.email")).isEmpty();
        assertThat(System.getProperty("supplierops.bootstrap.admin.password")).isEmpty();
        assertThat(System.getProperty("springdoc.api-docs.enabled")).isEqualTo("true");
        assertThat(System.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("true");
    }
}
