package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractReportApiTest;
import com.supplierops.user.domain.UserRole;

import tools.jackson.databind.JsonNode;

/**
 * KPI per fornitore: numeri attesi su un dataset costruito con le API reali.
 *
 * <p>Cinque fornitori con storie diverse: uno puntuale, uno in ritardo rispetto alla data promessa,
 * uno con un ordine parziale e due contestazioni, uno con un ordine annullato (che non deve entrare
 * nei KPI) e uno con un ordine approvato e mai consegnato. Le asserzioni guardano i
 * <strong>numeri</strong> — numeratori, denominatori e valori — non solo lo status: un KPI che
 * risponde 200 con il valore sbagliato è il difetto che questa milestone deve rendere impossibile.</p>
 */
class ReportApiTest extends AbstractReportApiTest {

    private Dataset dataset;

    /** Identificativi dei fornitori che servono alle asserzioni. */
    private record Dataset(String buyer, String gammaSupplierId, String deltaSupplierId) {
    }

    /**
     * Costruisce il dataset una volta per test, con il percorso completo delle API.
     *
     * <p>Le approvazioni dei fornitori "storici" vengono spostate indietro di cinque giorni: è
     * l'unico modo per avere un ordine puntuale e uno in ritardo senza aspettare. La consegna,
     * invece, passa sempre dall'API e avviene adesso.</p>
     */
    private Dataset dataset() {
        if (dataset != null) {
            return dataset;
        }
        String buyer = buyerToken("buyer@example.com");
        String manager = pmToken("pm@example.com");

        // Puntuale: approvato cinque giorni fa, consegna completa oggi, 10 giorni promessi.
        String alfaProduct = createProduct(buyer, "SKU-ALFA", "Viti M6");
        String alfa = createSupplier(buyer, "Alfa Srl", "IT11111111111");
        String alfaOrder = approvedOrderFor(buyer, manager, alfa, alfaProduct, "10", "12.3456", 10);
        backdateApproval(alfaOrder, 5);
        deliver(buyer, alfaOrder, "SKU-ALFA", "10");

        // In ritardo: approvato cinque giorni fa, 2 giorni promessi, consegna completa oggi.
        String betaProduct = createProduct(buyer, "SKU-BETA", "Dadi M6");
        String beta = createSupplier(buyer, "Beta Srl", "IT22222222222");
        String betaOrder = approvedOrderFor(buyer, manager, beta, betaProduct, "10", "5.0000", 2);
        backdateApproval(betaOrder, 5);
        deliver(buyer, betaOrder, "SKU-BETA", "10");

        // Parziale con contestazioni: 4 pezzi su 10, più un ordine approvato oggi e mai consegnato.
        String gammaProduct = createProduct(buyer, "SKU-GAMMA", "Rondelle");
        String gamma = createSupplier(buyer, "Gamma Srl", "IT33333333333");
        String gammaPartial = approvedOrderFor(buyer, manager, gamma, gammaProduct, "10", "3.0000", 5);
        backdateApproval(gammaPartial, 5);
        deliver(buyer, gammaPartial, "SKU-GAMMA", "4");
        openedIncidentId(createIncident(buyer, gammaPartial, "LATE_DELIVERY",
                "La merce e' arrivata dopo il termine promesso"));
        String damaged = openedIncidentId(createIncident(buyer, gammaPartial, "DAMAGED_GOODS",
                "Due colli su quattro sono ammaccati"));
        assertThat(closeIncident(buyer, damaged, "resolve", "Colli sostituiti dal fornitore").status())
                .isEqualTo(200);
        approvedOrderFor(buyer, manager, gamma, gammaProduct, "4", "3.0000", 5);

        // Annullato: approvato oggi, nessuna consegna, quindi l'annullamento è ammesso.
        String deltaProduct = createProduct(buyer, "SKU-DELTA", "Bulloni");
        String delta = createSupplier(buyer, "Delta Srl", "IT44444444444");
        String deltaOrder = approvedOrderFor(buyer, manager, delta, deltaProduct, "2", "1.0000", 3);
        assertThat(action(buyer, deltaOrder, "cancel").status()).isEqualTo(200);

        // Approvato e mai consegnato: compare nell'elenco, ma senza metriche di consegna.
        String epsilonProduct = createProduct(buyer, "SKU-EPSILON", "Chiodi");
        String epsilon = createSupplier(buyer, "Epsilon Srl", "IT55555555555");
        String epsilonOrder = approvedOrderFor(buyer, manager, epsilon, epsilonProduct, "7", "2.0000", 4);
        backdateApproval(epsilonOrder, 5);

        dataset = new Dataset(buyer, gamma, delta);
        return dataset;
    }

    private static String window() {
        return "?from=" + TODAY.minusDays(10) + "&to=" + TODAY + "&size=20";
    }

    @Test
    void theListShowsTheCanonicalNumbersPerSupplier() {
        Dataset data = dataset();
        JsonNode page = reportPage(data.buyer(), window());

        // Quattro fornitori con ordini approvati nella finestra; Delta (annullato) non compare.
        assertThat(page.get("totalElements").asLong()).isEqualTo(4);
        assertThat(texts(page.get("content"), "supplierName"))
                .containsExactly("Alfa Srl", "Beta Srl", "Epsilon Srl", "Gamma Srl");

        JsonNode alfa = entryOf(page, "Alfa Srl").get("metrics");
        assertThat(alfa.get("onTimeDeliveryRate").get("value").decimalValue())
                .isEqualByComparingTo("1.0000");
        assertThat(alfa.get("onTimeDeliveryRate").get("numerator").asLong()).isEqualTo(1);
        assertThat(alfa.get("onTimeDeliveryRate").get("denominator").asLong()).isEqualTo(1);
        assertThat(alfa.get("fillRate").get("value").decimalValue()).isEqualByComparingTo("1.0000");
        assertThat(alfa.get("fillRate").get("numerator").decimalValue()).isEqualByComparingTo("10");
        assertThat(alfa.get("fillRate").get("denominator").decimalValue()).isEqualByComparingTo("10");
        assertThat(alfa.get("averageLeadTimeDays").get("value").decimalValue())
                .isEqualByComparingTo("5.0000");
        assertThat(alfa.get("averageLeadTimeDays").get("numerator").asLong()).isEqualTo(5);
        assertThat(alfa.get("averageLeadTimeDays").get("denominator").asLong()).isEqualTo(1);
        assertThat(alfa.get("incidentRate").get("value").decimalValue())
                .isEqualByComparingTo("0.0000");

        JsonNode beta = entryOf(page, "Beta Srl").get("metrics");
        assertThat(beta.get("onTimeDeliveryRate").get("value").decimalValue())
                .isEqualByComparingTo("0.0000");
        assertThat(beta.get("onTimeDeliveryRate").get("numerator").asLong()).isZero();
        assertThat(beta.get("onTimeDeliveryRate").get("denominator").asLong()).isEqualTo(1);
        assertThat(beta.get("fillRate").get("value").decimalValue()).isEqualByComparingTo("1.0000");

        // Gamma: nessun ordine completato, quindi on-time non ha denominatore.
        JsonNode gamma = entryOf(page, "Gamma Srl").get("metrics");
        assertThat(gamma.get("onTimeDeliveryRate").get("value").isNull()).isTrue();
        assertThat(gamma.get("onTimeDeliveryRate").get("denominator").asLong()).isZero();
        assertThat(gamma.get("fillRate").get("value").decimalValue()).isEqualByComparingTo("0.4000");
        assertThat(gamma.get("fillRate").get("numerator").decimalValue()).isEqualByComparingTo("4");
        assertThat(gamma.get("fillRate").get("denominator").decimalValue()).isEqualByComparingTo("10");
        assertThat(gamma.get("averageLeadTimeDays").get("value").decimalValue())
                .isEqualByComparingTo("5.0000");
        assertThat(gamma.get("incidentRate").get("value").decimalValue())
                .isEqualByComparingTo("1.0000");
        assertThat(gamma.get("incidentRate").get("numerator").asLong()).isEqualTo(2);
        assertThat(gamma.get("incidentRate").get("denominator").asLong()).isEqualTo(2);

        // Epsilon: un ordine approvato e nessuna consegna. Compare, ma le metriche di consegna
        // sono null e i conteggi restano zero: "nessun dato" non è "prestazione nulla".
        JsonNode epsilon = entryOf(page, "Epsilon Srl").get("metrics");
        assertThat(epsilon.get("onTimeDeliveryRate").get("value").isNull()).isTrue();
        assertThat(epsilon.get("onTimeDeliveryRate").get("numerator").asLong()).isZero();
        assertThat(epsilon.get("onTimeDeliveryRate").get("denominator").asLong()).isZero();
        assertThat(epsilon.get("fillRate").get("value").isNull()).isTrue();
        assertThat(epsilon.get("fillRate").get("denominator").decimalValue())
                .isEqualByComparingTo("0");
        assertThat(epsilon.get("averageLeadTimeDays").get("value").isNull()).isTrue();
        assertThat(epsilon.get("incidentRate").get("value").decimalValue())
                .isEqualByComparingTo("0.0000");
        assertThat(epsilon.get("incidentRate").get("denominator").asLong()).isEqualTo(1);
    }

    @Test
    void theWindowIsInclusiveOnBothEndsAndIsValidated() {
        Dataset data = dataset();
        String today = TODAY.toString();

        // Solo gli ordini approvati oggi: l'ordine approvato e poi annullato non entra in B.
        JsonNode todayPage = reportPage(data.buyer(), "?from=" + today + "&to=" + today + "&size=20");
        assertThat(todayPage.get("totalElements").asLong()).isEqualTo(1);
        assertThat(texts(todayPage.get("content"), "supplierName")).containsExactly("Gamma Srl");
        JsonNode gammaToday = entryOf(todayPage, "Gamma Srl").get("metrics");
        assertThat(gammaToday.get("onTimeDeliveryRate").get("value").isNull()).isTrue();
        assertThat(gammaToday.get("fillRate").get("value").isNull()).isTrue();
        assertThat(gammaToday.get("averageLeadTimeDays").get("value").isNull()).isTrue();
        assertThat(gammaToday.get("incidentRate").get("value").decimalValue())
                .isEqualByComparingTo("0.0000");
        assertThat(gammaToday.get("incidentRate").get("denominator").asLong()).isEqualTo(1);

        // Estremo inferiore incluso: la data di approvazione vale esattamente il giorno indicato.
        JsonNode boundary = reportPage(data.buyer(),
                "?from=" + TODAY.minusDays(5) + "&to=" + TODAY.minusDays(5) + "&size=20");
        assertThat(boundary.get("totalElements").asLong()).isEqualTo(4);
        assertThat(texts(boundary.get("content"), "supplierName"))
                .containsExactly("Alfa Srl", "Beta Srl", "Epsilon Srl", "Gamma Srl");

        // Finestra senza ordini: nessun fornitore, nessun errore.
        JsonNode empty = reportPage(data.buyer(),
                "?from=" + TODAY.minusDays(10) + "&to=" + TODAY.minusDays(6));
        assertThat(empty.get("totalElements").asLong()).isZero();
        assertThat(empty.get("content").size()).isZero();

        // from > to: richiesta invalida, non un risultato vuoto.
        ApiResponse reversed = get(
                "/api/v1/reports/suppliers?from=" + today + "&to=" + TODAY.minusDays(1),
                data.buyer());
        assertThat(reversed.status()).isEqualTo(400);
        assertThat(reversed.code()).isEqualTo("validation_failed");

        // Ordinare per metrica introdurrebbe una classifica: solo il nome è ammesso.
        ApiResponse byMetric = get("/api/v1/reports/suppliers?sort=onTimeDeliveryRate", data.buyer());
        assertThat(byMetric.status()).isEqualTo(400);
        assertThat(byMetric.code()).isEqualTo("validation_failed");

        JsonNode descending = reportPage(data.buyer(), "?sort=supplierName,desc&size=20");
        assertThat(texts(descending.get("content"), "supplierName"))
                .containsExactly("Gamma Srl", "Epsilon Srl", "Beta Srl", "Alfa Srl");

        // Senza parametri vale l'ultimo trimestre, che comprende tutti i cinque giorni indietro.
        JsonNode defaultWindow = reportPage(data.buyer(), "");
        assertThat(defaultWindow.get("totalElements").asLong()).isEqualTo(4);
        assertThat(defaultWindow.get("size").asInt()).isEqualTo(20);
        assertThat(defaultWindow.get("page").asInt()).isZero();
    }

    @Test
    void theDetailAddsTheCountsBehindEveryNumber() {
        Dataset data = dataset();
        JsonNode gamma = supplierReport(data.buyer(), data.gammaSupplierId(), window());

        assertThat(gamma.get("supplierName").asString()).isEqualTo("Gamma Srl");
        assertThat(gamma.get("from").asString()).isEqualTo(TODAY.minusDays(10).toString());
        assertThat(gamma.get("to").asString()).isEqualTo(TODAY.toString());
        assertThat(gamma.get("metrics").get("fillRate").get("value").decimalValue())
                .isEqualByComparingTo("0.4000");

        JsonNode counts = gamma.get("counts");
        assertThat(counts.get("approvedOrders").asLong()).isEqualTo(2);
        assertThat(counts.get("completedOrders").asLong()).isZero();
        assertThat(counts.get("deliveredOrders").asLong()).isEqualTo(1);
        assertThat(counts.get("deliveredOrderLines").asLong()).isEqualTo(1);
        assertThat(counts.get("openIncidents").asLong()).isEqualTo(1);
        JsonNode byType = counts.get("incidentsByType");
        assertThat(byType.size()).isEqualTo(5);
        assertThat(byType.get("LATE_DELIVERY").asLong()).isEqualTo(1);
        assertThat(byType.get("DAMAGED_GOODS").asLong()).isEqualTo(1);
        assertThat(byType.get("SHORT_QUANTITY").asLong()).isZero();
        assertThat(byType.get("WRONG_ITEM").asLong()).isZero();
        assertThat(byType.get("OTHER").asLong()).isZero();

        // Fornitore esistente ma senza ordini nella finestra: assenza di dati, non un errore.
        JsonNode delta = supplierReport(data.buyer(), data.deltaSupplierId(), window());
        assertThat(delta.get("supplierName").asString()).isEqualTo("Delta Srl");
        assertThat(delta.get("counts").get("approvedOrders").asLong()).isZero();
        assertThat(delta.get("counts").get("completedOrders").asLong()).isZero();
        assertThat(delta.get("counts").get("deliveredOrderLines").asLong()).isZero();
        assertThat(delta.get("counts").get("openIncidents").asLong()).isZero();
        assertThat(delta.get("metrics").get("incidentRate").get("value").isNull()).isTrue();
        assertThat(delta.get("metrics").get("incidentRate").get("denominator").asLong()).isZero();

        ApiResponse missing = get("/api/v1/reports/suppliers/" + UUID.randomUUID() + window(),
                data.buyer());
        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.code()).isEqualTo("not_found");
    }

    @Test
    void reportsAreReadableByEveryRoleAndExposeNoWrite() {
        String viewer = loginAs("viewer@example.com", UserRole.VIEWER);
        ApiResponse list = get("/api/v1/reports/suppliers", viewer);
        assertThat(list.status()).isEqualTo(200);
        assertThat(list.json().get("content").size()).isZero();

        ApiResponse anonymous = get("/api/v1/reports/suppliers", null);
        assertThat(anonymous.status()).isEqualTo(401);
        assertThat(anonymous.code()).isEqualTo("unauthorized");

        // Il modulo non espone alcuna scrittura: nessun POST, PUT, PATCH o DELETE.
        ApiResponse write = post("/api/v1/reports/suppliers", "", viewer);
        assertThat(write.status()).isEqualTo(405);
        assertThat(write.code()).isEqualTo("method_not_allowed");
    }
}
