package com.supplierops.intake;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Guardia fra i cinque PDF di esempio e l'allowlist delle estrazioni canoniche.
 *
 * <p>Il percorso pubblico riconosce il documento dalla sua impronta SHA-256 e riusa
 * l'estrazione registrata in {@code n8n/replay/extractions.json}. Se qualcuno rigenera i PDF
 * senza aggiornare quell'elenco, la demo pubblica smetterebbe di riconoscere i campioni in
 * silenzio: questo test rende il disallineamento rosso in CI. Verifica anche che i campioni
 * citino la richiesta dedicata e la validità concordata (31/12/2030), così una rigenerazione
 * distratta non lascia date del passato.</p>
 */
class IntakeReplayAllowlistTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path SAMPLES = Path.of("n8n", "samples");
    private static final Path REPLAY = Path.of("n8n", "replay", "extractions.json");

    @Test
    void theAllowlistContainsExactlyTheFingerprintsOfTheFiveSamples() throws IOException {
        Map<String, String> hashesByFile = sampleHashes();
        JsonNode replay = JSON.readTree(Files.readString(REPLAY, StandardCharsets.UTF_8));

        assertThat(hashesByFile).hasSize(5);
        assertThat(replay.propertyNames())
                .as("ogni file in n8n/samples ha la propria estrazione e nessuna impronta è orfana")
                .containsExactlyInAnyOrderElementsOf(hashesByFile.values());
    }

    @Test
    void theReplayDataPassesTheSameExtractionShapeAsTheModel() throws IOException {
        Map<String, String> hashesByFile = sampleHashes();
        JsonNode replay = JSON.readTree(Files.readString(REPLAY, StandardCharsets.UTF_8));

        for (String fileName : hashesByFile.keySet()) {
            JsonNode extraction = replay.get(hashesByFile.get(fileName));
            assertThat(extraction.get("rfqNumber").asString()).isEqualTo("RFQ-2026-000002");
            assertThat(extraction.get("currency").asString()).isEqualTo("EUR");
            assertThat(extraction.get("lines").isArray()).isTrue();
            assertThat(extraction.get("issues").isArray()).isTrue();
            for (int index = 0; index < extraction.get("lines").size(); index++) {
                JsonNode line = extraction.get("lines").get(index);
                assertThat(line.get("sku").isString()).isTrue();
                assertThat(line.get("unitPrice").isString()).isTrue();
                assertThat(line.get("leadTimeDays").isIntegralNumber()).isTrue();
            }
        }

        JsonNode first = replay.get(hashesByFile.get("01-offerta-tabella-semplice.pdf"));
        assertThat(first.get("supplierVatNumber").asString()).isEqualTo("IT11111111111");
        assertThat(first.get("validUntil").asString()).isEqualTo("2030-12-31");
        assertThat(first.get("issues").size()).isZero();
        assertThat(first.get("lines").size()).isEqualTo(4);
        assertThat(first.get("lines").get(0).get("unitPrice").asString()).isEqualTo("1.1000");
        assertThat(first.get("lines").get(0).get("leadTimeDays").asInt()).isEqualTo(10);

        JsonNode second = replay.get(hashesByFile.get("02-offerta-intestazione.pdf"));
        assertThat(second.get("supplierVatNumber").asString()).isEqualTo("IT22222222222");
        assertThat(second.get("validUntil").asString()).isEqualTo("2030-12-31");
        assertThat(second.get("lines").get(0).get("unitPrice").asString()).isEqualTo("1.1500");

        JsonNode third = replay.get(hashesByFile.get("03-offerta-due-colonne.pdf"));
        assertThat(third.get("supplierVatNumber").asString()).isEqualTo("IT33333333333");
        assertThat(third.get("validUntil").asString()).isEqualTo("2030-12-31");
        assertThat(third.get("lines").get(3).get("leadTimeDays").asInt()).isEqualTo(3);

        JsonNode fourth = replay.get(hashesByFile.get("04-offerta-dato-ambiguo.pdf"));
        assertThat(fourth.get("supplierVatNumber").asString()).isEqualTo("IT11111111111");
        assertThat(fourth.get("validUntil").isNull()).as("la validità ambigua resta non determinata").isTrue();
        assertThat(fourth.get("issues").size()).isEqualTo(1);
        assertThat(fourth.get("issues").get(0).get("field").asString()).isEqualTo("validUntil");
        assertThat(fourth.get("issues").get(0).get("kind").asString()).isEqualTo("AMBIGUOUS");

        JsonNode fifth = replay.get(hashesByFile.get("05-offerta-sku-inesistente.pdf"));
        assertThat(fifth.get("supplierVatNumber").asString()).isEqualTo("IT22222222222");
        assertThat(fifth.get("validUntil").asString()).isEqualTo("2030-12-31");
        assertThat(fifth.get("lines").size()).isEqualTo(3);
        assertThat(fifth.get("lines").get(2).get("sku").asString()).isEqualTo("DEMO-005");
    }
    @Test
    void theSamplesCarryTheDedicatedRfqAndTheAgreedValidity() throws IOException {
        Map<String, byte[]> bytesByFile = new LinkedHashMap<>();
        try (var stream = Files.list(SAMPLES)) {
            List<Path> files = stream.filter(path -> path.getFileName().toString().endsWith(".pdf"))
                    .sorted().toList();
            for (Path file : files) {
                bytesByFile.put(file.getFileName().toString(), Files.readAllBytes(file));
            }
        }
        assertThat(bytesByFile.keySet()).containsExactly(
                "01-offerta-tabella-semplice.pdf",
                "02-offerta-intestazione.pdf",
                "03-offerta-due-colonne.pdf",
                "04-offerta-dato-ambiguo.pdf",
                "05-offerta-sku-inesistente.pdf");
        bytesByFile.forEach((fileName, bytes) -> {
            String text = new String(bytes, StandardCharsets.ISO_8859_1);
            assertThat(text).as("%s cita la RFQ dedicata", fileName)
                    .contains("RFQ-2026-000002");
            assertThat(text).as("%s contiene la validità concordata", fileName)
                    .contains("31/12/2030");
        });
        String ambiguous = new String(bytesByFile.get("04-offerta-dato-ambiguo.pdf"),
                StandardCharsets.ISO_8859_1);
        assertThat(ambiguous).as("il campione 4 resta volutamente ambiguo")
                .contains("31/12/2031");
    }

    private static Map<String, String> sampleHashes() throws IOException {
        Map<String, String> hashes = new LinkedHashMap<>();
        try (var stream = Files.list(SAMPLES)) {
            List<Path> files = stream.filter(path -> path.getFileName().toString().endsWith(".pdf"))
                    .sorted().toList();
            for (Path file : files) {
                hashes.put(file.getFileName().toString(), sha256(Files.readAllBytes(file)));
            }
        }
        return hashes;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 non disponibile", error);
        }
    }
}
