package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Contatti annidati sotto il fornitore: creazione, primario unico, modifica e cancellazione fisica.
 *
 * <p>Il contatto è la sola entity di dominio cancellabile: il test verifica che dopo il
 * {@code DELETE} sparisca davvero dal dettaglio del fornitore e che un contatto di un altro
 * fornitore non sia raggiungibile dal percorso sbagliato.</p>
 */
class SupplierContactsApiTest extends AbstractApiIntegrationTest {

    private String buyerToken() {
        return loginAs("buyer@example.com", UserRole.BUYER);
    }

    private String createSupplier(String token, String name, String vatNumber) {
        ApiResponse response = post("/api/v1/suppliers",
                body(Map.of("name", name, "vatNumber", vatNumber, "countryCode", "IT")), token);
        if (response.status() != 201) {
            throw new IllegalStateException("Creazione fornitore fallita: " + response.body());
        }
        return response.json().get("id").asString();
    }

    private ApiResponse addContact(String token, String supplierId, String fullName, Boolean primary) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("fullName", fullName);
        payload.put("email", fullName.toLowerCase().replace(' ', '.') + "@example.com");
        payload.put("jobTitle", "Ufficio acquisti");
        if (primary != null) {
            payload.put("primaryContact", primary);
        }
        return post("/api/v1/suppliers/" + supplierId + "/contacts", body(payload), token);
    }

    private int primaryCount(String token, String supplierId) {
        var contacts = get("/api/v1/suppliers/" + supplierId, token).json().get("contacts");
        int primaries = 0;
        for (int i = 0; i < contacts.size(); i++) {
            if (contacts.get(i).get("primaryContact").asBoolean()) {
                primaries++;
            }
        }
        return primaries;
    }

    @Test
    void addContactReturns201WithLocationAndAppearsInTheDetail() {
        String token = buyerToken();
        String supplierId = createSupplier(token, "Acme", "IT11111111111");

        ApiResponse created = addContact(token, supplierId, "Mario Rossi", null);

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.json().get("primaryContact").asBoolean()).isFalse();
        assertThat(created.header("Location"))
                .endsWith("/api/v1/suppliers/" + supplierId + "/contacts/"
                        + created.json().get("id").asString());

        var detail = get("/api/v1/suppliers/" + supplierId, token).json();
        assertThat(detail.get("contacts").size()).isEqualTo(1);
        assertThat(detail.get("contacts").get(0).get("fullName").asString()).isEqualTo("Mario Rossi");
        assertThat(detail.get("contacts").get(0).get("jobTitle").asString())
                .isEqualTo("Ufficio acquisti");
    }

    @Test
    void newPrimaryTakesTheFlagFromThePreviousOne() {
        String token = buyerToken();
        String supplierId = createSupplier(token, "Acme", "IT11111111111");
        String firstId = addContact(token, supplierId, "Mario Rossi", true).json().get("id").asString();

        ApiResponse second = addContact(token, supplierId, "Lucia Bianchi", true);

        assertThat(second.status()).isEqualTo(201);
        assertThat(second.json().get("primaryContact").asBoolean()).isTrue();
        assertThat(primaryCount(token, supplierId)).isEqualTo(1);

        var contacts = get("/api/v1/suppliers/" + supplierId, token).json().get("contacts");
        for (int i = 0; i < contacts.size(); i++) {
            var contact = contacts.get(i);
            boolean isFirst = contact.get("id").asString().equals(firstId);
            assertThat(contact.get("primaryContact").asBoolean()).isEqualTo(!isFirst);
        }
    }

    @Test
    void contactOfAnotherSupplierIsNotFound() {
        String token = buyerToken();
        String acmeId = createSupplier(token, "Acme", "IT11111111111");
        String betaId = createSupplier(token, "Beta", "IT22222222222");
        String contactId = addContact(token, acmeId, "Mario Rossi", true).json().get("id").asString();

        ApiResponse throughWrongSupplier = patch("/api/v1/suppliers/" + betaId + "/contacts/" + contactId,
                body(Map.of("jobTitle", "Direttore")), token);
        ApiResponse deleteThroughWrongSupplier = delete(
                "/api/v1/suppliers/" + betaId + "/contacts/" + contactId, token);

        assertThat(throughWrongSupplier.status()).isEqualTo(404);
        assertThat(throughWrongSupplier.code()).isEqualTo("not_found");
        assertThat(deleteThroughWrongSupplier.status()).isEqualTo(404);
    }

    @Test
    void deleteRemovesTheContactFromTheSupplierDetail() {
        String token = buyerToken();
        String supplierId = createSupplier(token, "Acme", "IT11111111111");
        String contactId = addContact(token, supplierId, "Mario Rossi", true).json().get("id").asString();

        ApiResponse deleted = delete("/api/v1/suppliers/" + supplierId + "/contacts/" + contactId, token);

        assertThat(deleted.status()).isEqualTo(204);
        assertThat(get("/api/v1/suppliers/" + supplierId, token).json().get("contacts").size()).isZero();
        assertThat(delete("/api/v1/suppliers/" + supplierId + "/contacts/" + contactId, token).status())
                .isEqualTo(404);
    }

    @Test
    void patchUpdatesFieldsAndCanClearOptionalValues() {
        String token = buyerToken();
        String supplierId = createSupplier(token, "Acme", "IT11111111111");
        String contactId = addContact(token, supplierId, "Mario Rossi", null).json().get("id").asString();

        ApiResponse updated = patch("/api/v1/suppliers/" + supplierId + "/contacts/" + contactId,
                body(Map.of("fullName", "Mario Rossi Bianchi", "jobTitle", "")), token);

        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.json().get("fullName").asString()).isEqualTo("Mario Rossi Bianchi");
        assertThat(updated.json().get("jobTitle").isNull()).isTrue();

        ApiResponse primary = patch("/api/v1/suppliers/" + supplierId + "/contacts/" + contactId,
                body(Map.of("primaryContact", true)), token);
        assertThat(primary.status()).isEqualTo(200);
        assertThat(primary.json().get("primaryContact").asBoolean()).isTrue();
    }

    @Test
    void invalidContactAndEmptyPatchAreRejected() {
        String token = buyerToken();
        String supplierId = createSupplier(token, "Acme", "IT11111111111");

        ApiResponse invalid = post("/api/v1/suppliers/" + supplierId + "/contacts",
                body(Map.of("fullName", " ", "email", "non-una-email")), token);
        String contactId = addContact(token, supplierId, "Mario Rossi", null).json().get("id").asString();
        ApiResponse emptyPatch = patch("/api/v1/suppliers/" + supplierId + "/contacts/" + contactId,
                "{}", token);

        assertThat(invalid.status()).isEqualTo(400);
        assertThat(invalid.code()).isEqualTo("validation_failed");
        assertThat(invalid.json().get("errors").toString()).contains("fullName", "email");
        assertThat(emptyPatch.status()).isEqualTo(400);
        assertThat(emptyPatch.code()).isEqualTo("validation_failed");
    }

    @Test
    void contactForAnUnknownSupplierIsNotFound() {
        String token = buyerToken();

        ApiResponse response = post("/api/v1/suppliers/" + UUID.randomUUID() + "/contacts",
                body(Map.of("fullName", "Mario Rossi", "email", "mario@example.com")), token);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.code()).isEqualTo("not_found");
    }
}
