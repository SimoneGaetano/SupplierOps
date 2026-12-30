package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.support.FakeLlmServer;
import com.supplierops.user.domain.UserRole;

/**
 * Rate limit della chat: proprio, per coppia IP + utente, con {@code 429} e {@code Retry-After}.
 *
 * <p>Il contesto usa una soglia bassissima (due domande) perché il test non deve aspettare un
 * minuto: la scadenza della finestra è già coperta dal test del limitatore con l'orologio
 * controllato. Qui interessa il comportamento HTTP e il fatto che il tetto valga per la singola
 * persona: un altro utente dallo stesso IP non è bloccato.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "supplierops.assistant.rate-limit.max-attempts=2")
class AssistantRateLimitApiTest extends AbstractApiIntegrationTest {

    private static final FakeLlmServer LLM = new FakeLlmServer();

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        registry.add("supplierops.assistant.url", LLM::baseUrl);
        registry.add("supplierops.assistant.model", () -> "modello-di-prova");
    }

    @AfterAll
    static void stopProvider() {
        LLM.stop();
    }

    @Test
    void theThirdQuestionIsRefusedButAnotherUserIsNotBlocked() {
        String buyer = loginAs("rate-buyer@example.com", UserRole.BUYER);

        for (int attempt = 1; attempt <= 2; attempt++) {
            LLM.enqueue(FakeLlmServer.answer("Va bene."));
            ApiResponse allowed = chat(buyer, "Domanda numero " + attempt);
            assertThat(allowed.status()).as("domanda %s: %s", attempt, allowed.body())
                    .isEqualTo(200);
        }

        int callsBefore = LLM.requestCount();
        ApiResponse blocked = chat(buyer, "Domanda numero 3");

        assertThat(blocked.status()).isEqualTo(429);
        assertThat(blocked.isProblemJson()).isTrue();
        assertThat(blocked.code()).isEqualTo("too_many_attempts");
        String retryAfter = blocked.header("Retry-After");
        assertThat(retryAfter).as("header Retry-After mancante: %s", blocked.body()).isNotBlank();
        assertThat(Long.parseLong(retryAfter)).isBetween(1L, 60L);
        assertThat(LLM.requestCount()).as("la domanda rifiutata non arriva al provider")
                .isEqualTo(callsBefore);

        // Stesso IP, altro utente: il contatore è per persona.
        String other = loginAs("rate-other@example.com", UserRole.BUYER);
        LLM.enqueue(FakeLlmServer.answer("Va bene."));
        ApiResponse otherAllowed = chat(other, "Domanda di un altro utente");
        assertThat(otherAllowed.status()).as(otherAllowed.body()).isEqualTo(200);
    }

    private ApiResponse chat(String token, String message) {
        return post("/api/v1/assistant/chat", body(Map.of("message", message)), token);
    }
}
