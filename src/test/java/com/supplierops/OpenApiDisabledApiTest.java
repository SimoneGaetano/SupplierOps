package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.supplierops.support.AbstractApiIntegrationTest;

/**
 * Con la variabile di spegnimento, descrizione e Swagger UI non esistono più.
 *
 * <p>Il contesto è separato da quello degli altri test solo per le due proprietà: è il modo più
 * fedele per verificare l'interruttore, perché nessun endpoint viene creato da springdoc.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"springdoc.api-docs.enabled=false", "springdoc.swagger-ui.enabled=false"})
class OpenApiDisabledApiTest extends AbstractApiIntegrationTest {

    @Test
    void apiDocsAndSwaggerUiRespond404WhenDisabled() {
        assertThat(get("/v3/api-docs", null).status()).isEqualTo(404);
        assertThat(get("/swagger-ui/index.html", null).status()).isEqualTo(404);
        assertThat(get("/swagger-ui.html", null).status()).isEqualTo(404);
    }
}
