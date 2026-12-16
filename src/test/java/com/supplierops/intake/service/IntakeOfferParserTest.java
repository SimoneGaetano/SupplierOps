package com.supplierops.intake.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.supplierops.common.error.ApiFieldError;
import com.supplierops.intake.dto.IntakeOfferRequest;

import tools.jackson.databind.json.JsonMapper;

/**
 * Il parser dell'intake: presenza, tipo e formato dei campi, con tutti i problemi insieme.
 *
 * <p>È un test senza Spring perché il parser non ha dipendenze: prende un albero JSON e restituisce
 * valori più un elenco di problemi. I controlli di dominio (prezzo maggiore di zero, valuta
 * ammessa, richiesta invitata) non sono qui: stanno nel service, che li aggiunge alla stessa lista.
 * Qui si verifica che il parser non inventi valori e non si fermi al primo errore.</p>
 */
class IntakeOfferParserTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String VALID_HEADER = """
            "rfqNumber":"RFQ-2026-000001","supplierVatNumber":"IT12345678901","currency":"eur",
            "validUntil":"2027-01-31"
            """;

    private final IntakeOfferParser parser = new IntakeOfferParser();
    private final List<ApiFieldError> problems = new ArrayList<>();

    @Test
    void aCompleteDocumentIsReadWithoutProblems() {
        IntakeOfferRequest request = parse("""
                {%s,"note":"  Resa franco destino  ",
                 "lines":[{"sku":" SKU-001 ","unitPrice":"12.5000","leadTimeDays":7,"note":"   "},
                          {"sku":"SKU-002","unitPrice":8.25,"leadTimeDays":0}]}
                """.formatted(VALID_HEADER));

        assertThat(problems).isEmpty();
        assertThat(request.rfqNumber()).isEqualTo("RFQ-2026-000001");
        assertThat(request.supplierVatNumber()).isEqualTo("IT12345678901");
        assertThat(request.currency()).isEqualTo("eur");
        assertThat(request.validUntil()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(request.note()).isEqualTo("Resa franco destino");
        assertThat(request.lines()).hasSize(2);
        assertThat(request.lines().get(0).sku()).isEqualTo("SKU-001");
        assertThat(request.lines().get(0).unitPrice()).isEqualByComparingTo("12.5000");
        assertThat(request.lines().get(0).leadTimeDays()).isEqualTo(7);
        assertThat(request.lines().get(0).note()).isNull();
        assertThat(request.lines().get(1).unitPrice()).isEqualByComparingTo("8.25");
        assertThat(request.lines().get(1).note()).isNull();
    }

    @Test
    void missingOrNullRequiredFieldsAreAllReported() {
        IntakeOfferRequest request = parse("""
                {"rfqNumber":null,"supplierVatNumber":"   ","currency":null,"validUntil":null}
                """);

        assertThat(fields()).containsExactly("rfqNumber", "supplierVatNumber", "currency",
                "validUntil", "lines");
        assertThat(problems).allSatisfy(problem ->
                assertThat(problem.message()).contains("obbligator"));
        assertThat(request.rfqNumber()).isNull();
        assertThat(request.supplierVatNumber()).isNull();
        assertThat(request.currency()).isNull();
        assertThat(request.validUntil()).isNull();
        assertThat(request.lines()).isEmpty();
    }

    @Test
    void fieldsThatDecideStateProvenanceOrAmountsAreRejectedWithTheirOwnMessage() {
        parse("""
                {%s,"status":"SUBMITTED","source":"MANUAL","offerId":"x","subtotal":"1.00",
                 "totalAmount":"1.00",
                 "lines":[{"sku":"SKU-001","unitPrice":"1.0000","leadTimeDays":1}]}
                """.formatted(VALID_HEADER));

        assertThat(fields()).containsExactlyInAnyOrder("status", "source", "offerId", "subtotal",
                "totalAmount");
        assertThat(problems).allSatisfy(problem ->
                assertThat(problem.message()).contains("server"));
    }

    @Test
    void unknownFieldsAreRejectedAtEveryLevel() {
        parse("""
                {%s,"supplierId":"00000000-0000-0000-0000-000000000000",
                 "lines":[{"sku":"SKU-001","unitPrice":"1.0000","leadTimeDays":1,"quantity":10}]}
                """.formatted(VALID_HEADER));

        assertThat(fields()).containsExactlyInAnyOrder("supplierId", "lines[0].quantity");
        assertThat(messageFor("supplierId")).contains("non ammesso");
        assertThat(messageFor("lines[0].quantity")).contains("non ammesso");
    }

    @Test
    void aPriceMustBeNumeric() {
        parse(withLines("{\"sku\":\"SKU-001\",\"unitPrice\":\"12,50\",\"leadTimeDays\":1}"));

        assertThat(fields()).containsExactly("lines[0].unitPrice");
        assertThat(messageFor("lines[0].unitPrice")).contains("non numerico");
    }

    @Test
    void aPriceAllowsAtMostFourDecimalsAndZeroIsNotAFormatProblem() {
        parse(withLines("{\"sku\":\"SKU-001\",\"unitPrice\":\"12.34567\",\"leadTimeDays\":1}"));
        assertThat(messageFor("lines[0].unitPrice")).contains("4 decimali");

        problems.clear();
        IntakeOfferRequest zero = parse(
                withLines("{\"sku\":\"SKU-001\",\"unitPrice\":\"0\",\"leadTimeDays\":1}"));
        assertThat(problems).as("lo zero è un problema di dominio, non di formato").isEmpty();
        assertThat(zero.lines().get(0).unitPrice()).isEqualByComparingTo("0");
    }

    @Test
    void leadTimeMustBeAnInteger() {
        parse(withLines("{\"sku\":\"SKU-001\",\"unitPrice\":\"1.0000\",\"leadTimeDays\":\"7\"}"));
        assertThat(messageFor("lines[0].leadTimeDays")).contains("numero intero");

        problems.clear();
        parse(withLines("{\"sku\":\"SKU-001\",\"unitPrice\":\"1.0000\",\"leadTimeDays\":7.5}"));
        assertThat(messageFor("lines[0].leadTimeDays")).contains("numero intero");

        problems.clear();
        parse(withLines("{\"sku\":\"SKU-001\",\"unitPrice\":\"1.0000\",\"leadTimeDays\":null}"));
        assertThat(messageFor("lines[0].leadTimeDays")).contains("obbligatorio");
    }

    @Test
    void theValidityMustBeAnIsoDate() {
        parse("""
                {"rfqNumber":"RFQ-2026-000001","supplierVatNumber":"IT12345678901","currency":"EUR",
                 "validUntil":"31/01/2027",
                 "lines":[{"sku":"SKU-001","unitPrice":"1.0000","leadTimeDays":1}]}
                """);

        assertThat(fields()).containsExactly("validUntil");
        assertThat(messageFor("validUntil")).contains("yyyy-MM-dd");
    }

    @Test
    void linesMustBeANonEmptyArrayOfObjects() {
        parse("""
                {%s,"lines":[]}
                """.formatted(VALID_HEADER));
        assertThat(messageFor("lines")).contains("Almeno una riga");

        problems.clear();
        parse("""
                {%s,"lines":{}}
                """.formatted(VALID_HEADER));
        assertThat(messageFor("lines")).contains("elenco");

        problems.clear();
        parse("""
                {%s,"lines":["SKU-001"]}
                """.formatted(VALID_HEADER));
        assertThat(messageFor("lines[0]")).contains("oggetto JSON");
    }

    @Test
    void aNoteLongerThanTheColumnIsRejected() {
        parse("""
                {%s,"note":"%s",
                 "lines":[{"sku":"SKU-001","unitPrice":"1.0000","leadTimeDays":1}]}
                """.formatted(VALID_HEADER, "x".repeat(1001)));

        assertThat(fields()).containsExactly("note");
        assertThat(messageFor("note")).contains("1000");
    }

    @Test
    void aBodyThatIsNotAnObjectIsAProblemOfItsOwn() {
        IntakeOfferRequest request = parse("[]");

        assertThat(fields()).containsExactly("body");
        assertThat(request.lines()).isEmpty();
    }

    private IntakeOfferRequest parse(String json) {
        return parser.parse(JSON.readTree(json), problems);
    }

    /** Corpo con una sola riga, scritta per intero: i casi di formato cambiano un campo alla volta. */
    private String withLines(String line) {
        return """
                {%s,"lines":[%s]}
                """.formatted(VALID_HEADER, line);
    }

    private List<String> fields() {
        return problems.stream().map(ApiFieldError::field).toList();
    }

    private String messageFor(String field) {
        return problems.stream()
                .filter(problem -> problem.field().equals(field))
                .map(ApiFieldError::message)
                .findFirst()
                .orElse("");
    }
}
