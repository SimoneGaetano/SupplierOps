package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Primo test d'integrazione su PostgreSQL reale.
 *
 * <p>Il test avvia un container {@code postgres:18-alpine} con Testcontainers e lascia che
 * {@link ServiceConnection} sostituisca la configurazione del datasource con quella del container:
 * l'applicazione quindi usa lo stesso driver, lo stesso schema e le stesse migrazioni Flyway
 * dell'ambiente reale. Nessun database in memoria.</p>
 *
 * <p>{@code @Testcontainers} fallisce esplicitamente se Docker non è disponibile
 * ({@code disabledWithoutDocker} è {@code false} per default): il test non può essere saltato in silenzio.</p>
 */
@SpringBootTest
@Testcontainers
class DatabaseIntegrationTest {

    /** Stessa major dell'ambiente di sviluppo e della demo. */
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    /** Gli insert diretti dei test non devono dipendere dall'ordine dei metodi. */
    @BeforeEach
    void cleanCatalog() {
        jdbcTemplate.execute("""
                truncate table incident,
                               delivery_line, delivery,
                               purchase_order_line, purchase_order,
                               offer_line, offer,
                               rfq_line, rfq_invited_supplier, rfq,
                               supplier_contact, supplier, product
                """);
    }

    @Test
    void connectsToPostgreSql18() {
        assertThat(POSTGRES.isRunning()).isTrue();
        assertThat(POSTGRES.getDockerImageName()).startsWith("postgres:18");

        // Una query banale dimostra che il datasource di Boot punta davvero al container.
        assertThat(jdbcTemplate.queryForObject("select 1", Integer.class)).isEqualTo(1);

        String serverVersion = jdbcTemplate.queryForObject("select current_setting('server_version_num')", String.class);
        assertThat(serverVersion).startsWith("18");
        assertThat(jdbcTemplate.queryForObject("select version()", String.class)).startsWith("PostgreSQL 18");
    }

    @Test
    void appliesFlywayMigrationsOnTheRealDatabase() {
        Map<String, Object> baseline = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '1'");

        assertThat(baseline)
                .containsEntry("version", "1")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> usersAuth = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '2'");

        assertThat(usersAuth)
                .containsEntry("version", "2")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> suppliersCatalog = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '3'");

        assertThat(suppliersCatalog)
                .containsEntry("version", "3")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> rfq = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '4'");

        assertThat(rfq)
                .containsEntry("version", "4")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> offers = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '5'");

        assertThat(offers)
                .containsEntry("version", "5")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> orders = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '6'");

        assertThat(orders)
                .containsEntry("version", "6")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> deliveriesAndIncidents = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '7'");

        assertThat(deliveriesAndIncidents)
                .containsEntry("version", "7")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> kpiSupport = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '8'");

        assertThat(kpiSupport)
                .containsEntry("version", "8")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        Map<String, Object> offerIntake = jdbcTemplate.queryForMap(
                "select version, description, type, success from flyway_schema_history where version = '9'");

        assertThat(offerIntake)
                .containsEntry("version", "9")
                .containsEntry("type", "SQL")
                .containsEntry("success", true);

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where success = false", Integer.class)).isZero();

        // Le tre tabelle di M2 esistono nel database reale.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name in ('app_user', 'user_roles', 'refresh_token')
                """, Integer.class)).isEqualTo(3);

        // E così le tre anagrafiche di M3.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name in ('supplier', 'supplier_contact', 'product')
                """, Integer.class)).isEqualTo(3);

        // E le tre tabelle delle richieste di offerta di M4.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name in ('rfq', 'rfq_line', 'rfq_invited_supplier')
                """, Integer.class)).isEqualTo(3);

        // E le due tabelle delle offerte di M5.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name in ('offer', 'offer_line')
                """, Integer.class)).isEqualTo(2);

        // E le due tabelle degli ordini di M6.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name in ('purchase_order', 'purchase_order_line')
                """, Integer.class)).isEqualTo(2);

        // E le tre tabelle di consegne e incidenti di M7.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name in ('delivery', 'delivery_line', 'incident')
                """, Integer.class)).isEqualTo(3);

        // M8 aggiunge due colonne, non tabelle: i tempi promessi sulle righe (obbligatori, perché
        // ogni riga nasce da una riga d'offerta che li dichiara) e l'istante di annullamento
        // sull'ordine (facoltativo, valorizzato solo dallo stato CANCELLED).
        assertThat(jdbcTemplate.queryForObject("""
                select is_nullable from information_schema.columns
                 where table_schema = 'public'
                   and table_name = 'purchase_order_line'
                   and column_name = 'lead_time_days_snapshot'
                """, String.class)).isEqualTo("NO");
        assertThat(jdbcTemplate.queryForObject("""
                select is_nullable from information_schema.columns
                 where table_schema = 'public'
                   and table_name = 'purchase_order'
                   and column_name = 'cancelled_at'
                """, String.class)).isEqualTo("YES");

        // Flyway stesso conferma che non resta nulla da applicare.
        MigrationInfo current = flyway.info().current();
        assertThat(current).isNotNull();
        assertThat(current.getVersion().getVersion()).isEqualTo("10");
        assertThat(flyway.info().pending()).isEmpty();

        // M14.5 (V10) aggiunge l'etichetta della sessione sul refresh token e la tabella delle
        // preferenze utente: una riga per utente e i valori ammessi fissati dal database.
        assertThat(jdbcTemplate.queryForObject("""
                select is_nullable from information_schema.columns
                 where table_schema = 'public' and table_name = 'refresh_token'
                   and column_name = 'user_agent'
                """, String.class)).isEqualTo("YES");
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name = 'user_preferences'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                select indexdef from pg_indexes
                 where schemaname = 'public' and indexname = 'uq_user_preferences_user'
                """, String.class)).contains("UNIQUE", "user_id");

        // M11 non aggiunge tabelle: aggiunge la provenienza dell'offerta e la chiave di
        // idempotenza dell'intake, quest'ultima unica. Le offerte già presenti restano MANUAL.
        assertThat(jdbcTemplate.queryForObject("""
                select column_default from information_schema.columns
                 where table_schema = 'public' and table_name = 'offer' and column_name = 'source'
                """, String.class)).contains("MANUAL");
        assertThat(jdbcTemplate.queryForObject("""
                select is_nullable from information_schema.columns
                 where table_schema = 'public' and table_name = 'offer'
                   and column_name = 'intake_reference'
                """, String.class)).isEqualTo("YES");
        assertThat(jdbcTemplate.queryForObject("""
                select indexdef from pg_indexes
                 where schemaname = 'public' and indexname = 'uq_offer_intake_reference'
                """, String.class)).contains("UNIQUE", "intake_reference");
    }

    @Test
    void databaseEnforcesVatSkuCountryAndUnitOfMeasure() {
        // country_code: solo due lettere, già in maiuscolo
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into supplier (id, name, vat_number, country_code, active, created_at, updated_at)
                values (cast(? as uuid), 'Fornitore', 'IT12345678901', 'ITA', true, now(), now())
                """, UUID.randomUUID().toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // vat_number: il vincolo rifiuta un valore non normalizzato
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into supplier (id, name, vat_number, country_code, active, created_at, updated_at)
                values (cast(? as uuid), 'Fornitore', 'it 123 456', 'IT', true, now(), now())
                """, UUID.randomUUID().toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        insertSupplier("IT11111111111");
        assertThatThrownBy(() -> insertSupplier("IT11111111111"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // unit_of_measure: insieme chiuso
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into product (id, sku, name, unit_of_measure, active, created_at, updated_at)
                values (cast(? as uuid), 'SKU-1', 'Viti', 'LITRO', true, now(), now())
                """, UUID.randomUUID().toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbcTemplate.update("""
                insert into product (id, sku, name, unit_of_measure, active, created_at, updated_at)
                values (cast(? as uuid), 'SKU-1', 'Viti', 'PIECE', true, now(), now())
                """, UUID.randomUUID().toString());
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into product (id, sku, name, unit_of_measure, active, created_at, updated_at)
                values (cast(? as uuid), 'SKU-1', 'Viti doppie', 'PIECE', true, now(), now())
                """, UUID.randomUUID().toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void partialUniqueIndexAllowsOnlyOnePrimaryContactPerSupplier() {
        UUID acmeId = insertSupplier("IT11111111111");
        UUID betaId = insertSupplier("IT22222222222");

        insertContact(acmeId, true);

        assertThatThrownBy(() -> insertContact(acmeId, true))
                .isInstanceOf(DataIntegrityViolationException.class);

        // I contatti non primari non sono limitati, e il primario di un altro fornitore è ammesso.
        insertContact(acmeId, false);
        insertContact(acmeId, false);
        insertContact(betaId, true);

        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from supplier_contact
                 where supplier_id = cast(? as uuid) and primary_contact
                """, Integer.class, acmeId.toString())).isEqualTo(1);

        String indexDefinition = jdbcTemplate.queryForObject("""
                select indexdef from pg_indexes
                 where schemaname = 'public' and indexname = 'uq_supplier_contact_primary'
                """, String.class);
        assertThat(indexDefinition).contains("UNIQUE", "supplier_id", "WHERE");
    }

    @Test
    void supplierWithContactsCannotBeDeletedAtDatabaseLevel() {
        UUID supplierId = insertSupplier("IT11111111111");
        insertContact(supplierId, true);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from supplier where id = cast(? as uuid)", supplierId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseEnforcesRfqNumberStatusDueDateQuantityAndUniqueness() {
        UUID productId = insertProduct("SKU-1");
        UUID supplierId = insertSupplier("IT11111111111");

        // Il numero ha un formato fisso e non si ripete.
        assertThatThrownBy(() -> insertRfq("2026-000001"))
                .isInstanceOf(DataIntegrityViolationException.class);
        UUID rfqId = insertRfq("RFQ-2026-000001");
        assertThatThrownBy(() -> insertRfq("RFQ-2026-000001"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Lo stato appartiene all'insieme chiuso.
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into rfq (id, number, title, status, created_at, updated_at)
                values (cast(? as uuid), 'RFQ-2026-000900', 'Richiesta', 'PENDING', now(), now())
                """, UUID.randomUUID().toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Da SENT in poi scadenza e istante di invio sono obbligatori.
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into rfq (id, number, title, status, sent_at, created_at, updated_at)
                values (cast(? as uuid), 'RFQ-2026-000901', 'Richiesta', 'SENT', now(), now(), now())
                """, UUID.randomUUID().toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // La quantità richiesta deve essere positiva.
        assertThatThrownBy(() -> insertRfqLine(rfqId, productId, "0"))
                .isInstanceOf(DataIntegrityViolationException.class);
        insertRfqLine(rfqId, productId, "12.5");

        // Lo stesso prodotto non può comparire due volte nella stessa richiesta di offerta.
        assertThatThrownBy(() -> insertRfqLine(rfqId, productId, "3"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Gli invitati sono univoci per coppia (richiesta, fornitore).
        insertInvitation(rfqId, supplierId);
        assertThatThrownBy(() -> insertInvitation(rfqId, supplierId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Le foreign key impediscono di cancellare un prodotto o un fornitore referenziati.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from product where id = cast(? as uuid)", productId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from supplier where id = cast(? as uuid)", supplierId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from rfq where id = cast(? as uuid)", rfqId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseEnforcesOfferRulesAndASingleSelectedOfferPerRfq() {
        UUID productId = insertProduct("SKU-1");
        UUID supplierId = insertSupplier("IT11111111111");
        UUID otherSupplierId = insertSupplier("IT22222222222");
        UUID thirdSupplierId = insertSupplier("IT33333333333");
        UUID rfqId = insertRfq("RFQ-2026-000001");
        UUID rfqLineId = insertRfqLineReturningId(rfqId, productId, "12.5");

        // Stato e valuta appartengono a insiemi chiusi.
        assertThatThrownBy(() -> insertOffer(rfqId, supplierId, "WON", "EUR"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOffer(rfqId, supplierId, "DRAFT", "EURO"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Un fornitore risponde una volta sola a una richiesta di offerta.
        UUID offerId = insertOffer(rfqId, supplierId, "DRAFT", "EUR");
        assertThatThrownBy(() -> insertOffer(rfqId, supplierId, "DRAFT", "EUR"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Prezzo positivo, giorni di consegna non negativi, riga quotata una volta sola.
        assertThatThrownBy(() -> insertOfferLine(offerId, rfqLineId, "0", 3))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOfferLine(offerId, rfqLineId, "10", -1))
                .isInstanceOf(DataIntegrityViolationException.class);
        insertOfferLine(offerId, rfqLineId, "12.3456", 3);
        assertThatThrownBy(() -> insertOfferLine(offerId, rfqLineId, "1", 0))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Indice unico parziale: una sola offerta selezionata per richiesta di offerta.
        UUID selectedId = insertOffer(rfqId, otherSupplierId, "SUBMITTED", "EUR");
        jdbcTemplate.update("""
                update offer set status = 'SELECTED', selected_at = now()
                 where id = cast(? as uuid)
                """, selectedId.toString());
        UUID secondId = insertOffer(rfqId, thirdSupplierId, "SUBMITTED", "EUR");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update offer set status = 'SELECTED', selected_at = now()
                 where id = cast(? as uuid)
                """, secondId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        String indexDefinition = jdbcTemplate.queryForObject("""
                select indexdef from pg_indexes
                 where schemaname = 'public' and indexname = 'uq_offer_selected_per_rfq'
                """, String.class);
        assertThat(indexDefinition).contains("UNIQUE", "rfq_id", "WHERE");

        // Le foreign key impediscono di cancellare offerte con righe e righe di richiesta quotate.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from offer where id = cast(? as uuid)", offerId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from rfq_line where id = cast(? as uuid)", rfqLineId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Il contatore di versione della richiesta nasce a zero e serve al locking ottimistico.
        assertThat(jdbcTemplate.queryForObject(
                "select version from rfq where id = cast(? as uuid)", Long.class, rfqId.toString()))
                .isZero();
    }

    @Test
    void databaseEnforcesOrderRulesAndASingleOrderPerOffer() {
        UUID productId = insertProduct("SKU-1");
        UUID secondProductId = insertProduct("SKU-2");
        UUID supplierId = insertSupplier("IT11111111111");
        UUID rfqId = insertRfq("RFQ-2026-000001");
        UUID rfqLineId = insertRfqLineReturningId(rfqId, productId, "10");
        UUID secondRfqLineId = insertRfqLineReturningId(rfqId, secondProductId, "4");
        UUID offerId = insertOffer(rfqId, supplierId, "SUBMITTED", "EUR");
        UUID secondSupplierId = insertSupplier("IT22222222222");
        UUID secondOfferId = insertOffer(rfqId, secondSupplierId, "SUBMITTED", "EUR");
        UUID offerLineId = insertOfferLineReturningId(offerId, rfqLineId, "12.3456", 3);
        UUID secondOfferLineId = insertOfferLineReturningId(offerId, secondRfqLineId, "2.0000", 1);

        // Il numero ha un formato fisso e non si ripete.
        assertThatThrownBy(() -> insertOrder("2026-000001", offerId, rfqId, supplierId,
                "DRAFT", "NOT_STARTED", "123.46", "123.46"))
                .isInstanceOf(DataIntegrityViolationException.class);

        UUID orderId = insertOrder("PO-2026-000001", offerId, rfqId, supplierId,
                "DRAFT", "NOT_STARTED", "123.46", "123.46");

        // Un solo ordine per offerta: è la difesa contro il doppio ordine.
        assertThatThrownBy(() -> insertOrder("PO-2026-000002", offerId, rfqId, supplierId,
                "DRAFT", "NOT_STARTED", "123.46", "123.46"))
                .isInstanceOf(DataIntegrityViolationException.class);
        // Il numero non si ripete: un altro ordine, su un'altra offerta, con lo stesso numero.
        assertThatThrownBy(() -> insertOrder("PO-2026-000001", secondOfferId, rfqId, secondSupplierId,
                "DRAFT", "NOT_STARTED", "1.00", "1.00"))
                .isInstanceOf(DataIntegrityViolationException.class);
        // La valuta è un codice ISO 4217 in maiuscolo.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "update purchase_order set currency = 'EURO' where id = cast(? as uuid)",
                orderId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOrder("PO-2026-000003", offerId, rfqId, supplierId,
                "PENDING", "NOT_STARTED", "123.46", "123.46"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOrder("PO-2026-000004", offerId, rfqId, supplierId,
                "DRAFT", "PARTIAL", "123.46", "123.46"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOrder("PO-2026-000005", offerId, rfqId, supplierId,
                "DRAFT", "NOT_STARTED", "123.46", "999.99"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Approvato senza approvatore, rifiutato senza motivazione: i due check di coerenza.
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update purchase_order set status = 'APPROVED'
                 where id = cast(? as uuid)
                """, orderId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into purchase_order
                    (id, number, offer_id, rfq_id, supplier_id, status, fulfillment_status, currency,
                     subtotal, total_amount, rejection_reason, created_at, updated_at)
                values (cast(? as uuid), 'PO-2026-000006', cast(? as uuid), cast(? as uuid),
                        cast(? as uuid), 'REJECTED', 'NOT_STARTED', 'EUR',
                        cast('1.00' as numeric), cast('1.00' as numeric), null, now(), now())
                """, UUID.randomUUID().toString(), offerId.toString(), rfqId.toString(),
                supplierId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Righe: quantità positive, ricevuta fra zero e ordinata, unità dell'insieme chiuso.
        UUID lineId = insertOrderLine(orderId, offerLineId, productId, "12.3456", "10", "123.46");
        assertThat(jdbcTemplate.queryForObject("""
                select quantity_received from purchase_order_line where id = cast(? as uuid)
                """, BigDecimal.class, lineId.toString())).isEqualByComparingTo("0");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update purchase_order_line set quantity_received = cast('10.0001' as numeric)
                 where id = cast(? as uuid)
                """, lineId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update purchase_order_line set quantity_received = cast('-1' as numeric)
                 where id = cast(? as uuid)
                """, lineId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // I tempi promessi sono uno snapshot obbligatorio e non possono essere negativi.
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update purchase_order_line set lead_time_days_snapshot = -1
                 where id = cast(? as uuid)
                """, lineId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update purchase_order_line set lead_time_days_snapshot = null
                 where id = cast(? as uuid)
                """, lineId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> insertOrderLine(orderId, secondOfferLineId, secondProductId,
                "0", "4", "0"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOrderLine(orderId, secondOfferLineId, secondProductId,
                "1.0000", "0", "0"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOrderLineWithUnit(orderId, secondOfferLineId, secondProductId,
                "LITRO"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Le foreign key impediscono di cancellare l'ordine con righe e l'offerta ordinata.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from purchase_order where id = cast(? as uuid)", orderId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from offer where id = cast(? as uuid)", offerId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Il contatore di versione nasce a zero e serve al locking ottimistico.
        assertThat(jdbcTemplate.queryForObject(
                "select version from purchase_order where id = cast(? as uuid)", Long.class,
                orderId.toString())).isZero();
    }

    @Test
    void databaseEnforcesDeliveryAndIncidentRules() {
        UUID productId = insertProduct("SKU-1");
        UUID supplierId = insertSupplier("IT11111111111");
        UUID rfqId = insertRfq("RFQ-2026-000001");
        UUID rfqLineId = insertRfqLineReturningId(rfqId, productId, "10");
        UUID offerId = insertOffer(rfqId, supplierId, "SUBMITTED", "EUR");
        UUID offerLineId = insertOfferLineReturningId(offerId, rfqLineId, "12.3456", 3);
        UUID orderId = insertOrder("PO-2026-000001", offerId, rfqId, supplierId,
                "DRAFT", "NOT_STARTED", "123.46", "123.46");
        UUID orderLineId = insertOrderLine(orderId, offerLineId, productId, "12.3456", "10", "123.46");
        UUID userId = insertUser();

        UUID deliveryId = insertDelivery(orderId, userId);

        // Una quantità nulla o negativa non è una consegna parziale: è un errore.
        assertThatThrownBy(() -> insertDeliveryLine(deliveryId, orderLineId, "0"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertDeliveryLine(deliveryId, orderLineId, "-1"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // La stessa riga d'ordine compare una volta sola nella stessa consegna.
        insertDeliveryLine(deliveryId, orderLineId, "4");
        assertThatThrownBy(() -> insertDeliveryLine(deliveryId, orderLineId, "1"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Ultima difesa dell'invariante: la quantità ricevuta non supera l'ordinata.
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update purchase_order_line set quantity_received = cast('10.0001' as numeric)
                 where id = cast(? as uuid)
                """, orderLineId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        jdbcTemplate.update("""
                update purchase_order_line set quantity_received = cast('10' as numeric)
                 where id = cast(? as uuid)
                """, orderLineId.toString());

        // Tipo e stato dell'incidente appartengono a insiemi chiusi; la descrizione non è vuota.
        assertThatThrownBy(() -> insertIncident(orderId, userId, "LOST_PARCEL", "OPEN", "Testo"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertIncident(orderId, userId, "OTHER", "CLOSED", "Testo"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertIncident(orderId, userId, "OTHER", "OPEN", "   "))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Un incidente chiuso porta sempre chi ha chiuso, quando e la nota.
        UUID incidentId = insertIncident(orderId, userId, "DAMAGED_GOODS", "OPEN", "Colli ammaccati");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update incident set status = 'RESOLVED' where id = cast(? as uuid)
                """, incidentId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                update incident set status = 'RESOLVED', resolved_by = cast(? as uuid),
                                    resolved_at = now(), resolution_note = '   '
                 where id = cast(? as uuid)
                """, userId.toString(), incidentId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbcTemplate.update("""
                update incident set status = 'RESOLVED', resolved_by = cast(? as uuid),
                                    resolved_at = now(), resolution_note = 'Colli sostituiti'
                 where id = cast(? as uuid)
                """, userId.toString(), incidentId.toString());
        assertThat(jdbcTemplate.queryForObject(
                "select status from incident where id = cast(? as uuid)", String.class,
                incidentId.toString())).isEqualTo("RESOLVED");

        // Le foreign key impediscono di cancellare la consegna (ha righe che la referenziano) e
        // l'ordine (ha consegne). Il divieto di cancellare un incidente non è un vincolo del
        // database — nulla lo referenzia — ma una regola dell'API, che non espone alcun DELETE.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from delivery where id = cast(? as uuid)", deliveryId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from purchase_order where id = cast(? as uuid)", orderId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
        // Neppure l'utente che ha ricevuto la merce si cancella: la consegna lo referenzia.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "delete from app_user where id = cast(? as uuid)", userId.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID insertSupplier(String vatNumber) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into supplier (id, name, vat_number, country_code, active, created_at, updated_at)
                values (cast(? as uuid), ?, ?, 'IT', true, now(), now())
                """, id.toString(), "Fornitore " + vatNumber, vatNumber);
        return id;
    }

    private void insertContact(UUID supplierId, boolean primary) {
        jdbcTemplate.update("""
                insert into supplier_contact
                    (id, supplier_id, full_name, email, primary_contact, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), 'Contatto', 'contatto@example.com', ?, now(), now())
                """, UUID.randomUUID().toString(), supplierId.toString(), primary);
    }

    private UUID insertProduct(String sku) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into product (id, sku, name, unit_of_measure, active, created_at, updated_at)
                values (cast(? as uuid), ?, 'Viti', 'PIECE', true, now(), now())
                """, id.toString(), sku);
        return id;
    }

    private UUID insertRfq(String number) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into rfq (id, number, title, status, created_at, updated_at)
                values (cast(? as uuid), ?, 'Richiesta di offerta', 'DRAFT', now(), now())
                """, id.toString(), number);
        return id;
    }

    private void insertRfqLine(UUID rfqId, UUID productId, String quantity) {
        jdbcTemplate.update("""
                insert into rfq_line
                    (id, rfq_id, product_id, quantity_requested, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), cast(? as numeric), now(), now())
                """, UUID.randomUUID().toString(), rfqId.toString(), productId.toString(), quantity);
    }

    private void insertInvitation(UUID rfqId, UUID supplierId) {
        jdbcTemplate.update("""
                insert into rfq_invited_supplier (rfq_id, supplier_id, invited_at)
                values (cast(? as uuid), cast(? as uuid), now())
                """, rfqId.toString(), supplierId.toString());
    }

    private UUID insertRfqLineReturningId(UUID rfqId, UUID productId, String quantity) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into rfq_line
                    (id, rfq_id, product_id, quantity_requested, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), cast(? as numeric), now(), now())
                """, id.toString(), rfqId.toString(), productId.toString(), quantity);
        return id;
    }

    /** Offerta completa delle colonne obbligatorie dai vincoli: validità e istante di invio. */
    private UUID insertOffer(UUID rfqId, UUID supplierId, String status, String currency) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into offer
                    (id, rfq_id, supplier_id, status, currency, valid_until, submitted_at,
                     created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), ?, ?,
                        current_date, now(), now(), now())
                """, id.toString(), rfqId.toString(), supplierId.toString(), status, currency);
        return id;
    }

    private void insertOfferLine(UUID offerId, UUID rfqLineId, String unitPrice, int leadTimeDays) {
        jdbcTemplate.update("""
                insert into offer_line
                    (id, offer_id, rfq_line_id, unit_price, lead_time_days, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), cast(? as numeric), ?,
                        now(), now())
                """, UUID.randomUUID().toString(), offerId.toString(), rfqLineId.toString(),
                unitPrice, leadTimeDays);
    }

    /** Riga d'offerta di cui serve l'identificativo per costruire la riga d'ordine. */
    private UUID insertOfferLineReturningId(UUID offerId, UUID rfqLineId, String unitPrice,
                                            int leadTimeDays) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into offer_line
                    (id, offer_id, rfq_line_id, unit_price, lead_time_days, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), cast(? as numeric), ?,
                        now(), now())
                """, id.toString(), offerId.toString(), rfqLineId.toString(), unitPrice,
                leadTimeDays);
        return id;
    }

    /** Ordine delle colonne obbligatorie: gli istanti di esito restano nulli. */
    private UUID insertOrder(String number, UUID offerId, UUID rfqId, UUID supplierId, String status,
                             String fulfillmentStatus, String subtotal, String totalAmount) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into purchase_order
                    (id, number, offer_id, rfq_id, supplier_id, status, fulfillment_status, currency,
                     subtotal, total_amount, created_at, updated_at)
                values (cast(? as uuid), ?, cast(? as uuid), cast(? as uuid), cast(? as uuid), ?, ?,
                        'EUR', cast(? as numeric), cast(? as numeric), now(), now())
                """, id.toString(), number, offerId.toString(), rfqId.toString(),
                supplierId.toString(), status, fulfillmentStatus, subtotal, totalAmount);
        return id;
    }

    /** Riga d'ordine senza {@code quantity_received}: il valore deve arrivare dal default a zero. */
    private UUID insertOrderLine(UUID orderId, UUID offerLineId, UUID productId, String unitPrice,
                                 String quantityOrdered, String lineTotal) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into purchase_order_line
                    (id, purchase_order_id, offer_line_id, product_id, description_snapshot,
                     unit_of_measure_snapshot, unit_price_snapshot, lead_time_days_snapshot,
                     quantity_ordered, line_total, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), cast(? as uuid),
                        'Viti', 'PIECE', cast(? as numeric), 3, cast(? as numeric), cast(? as numeric),
                        now(), now())
                """, id.toString(), orderId.toString(), offerLineId.toString(), productId.toString(),
                unitPrice, quantityOrdered, lineTotal);
        return id;
    }

    private void insertOrderLineWithUnit(UUID orderId, UUID offerLineId, UUID productId,
                                         String unitOfMeasure) {
        jdbcTemplate.update("""
                insert into purchase_order_line
                    (id, purchase_order_id, offer_line_id, product_id, description_snapshot,
                     unit_of_measure_snapshot, unit_price_snapshot, lead_time_days_snapshot,
                     quantity_ordered, line_total, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), cast(? as uuid),
                        'Viti', ?, cast('1.0000' as numeric), 3, cast('1' as numeric),
                        cast('1.00' as numeric), now(), now())
                """, UUID.randomUUID().toString(), orderId.toString(), offerLineId.toString(),
                productId.toString(), unitOfMeasure);
    }

    /** Utente minimo, solo per soddisfare le foreign key di consegne e incidenti. */
    private UUID insertUser() {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into app_user (id, email, password_hash, full_name, active, created_at, updated_at)
                values (cast(? as uuid), ?, '$2a$10$abcdefghijklmnopqrstuv', 'Utente', true, now(), now())
                """, id.toString(), "utente-" + id + "@example.com");
        return id;
    }

    /** Consegna registrata a mano: {@code delivered_at} e {@code received_by} sono obbligatori. */
    private UUID insertDelivery(UUID orderId, UUID receivedBy) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into delivery
                    (id, purchase_order_id, delivered_at, received_by, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), now(), cast(? as uuid), now(), now())
                """, id.toString(), orderId.toString(), receivedBy.toString());
        return id;
    }

    private void insertDeliveryLine(UUID deliveryId, UUID orderLineId, String quantity) {
        jdbcTemplate.update("""
                insert into delivery_line
                    (id, delivery_id, purchase_order_line_id, quantity_delivered, created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), cast(? as uuid), cast(? as numeric),
                        now(), now())
                """, UUID.randomUUID().toString(), deliveryId.toString(), orderLineId.toString(),
                quantity);
    }

    /** Incidente aperto: gli stati successivi si raggiungono con un update esplicito. */
    private UUID insertIncident(UUID orderId, UUID openedBy, String type, String status,
                                String description) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into incident
                    (id, purchase_order_id, type, status, description, opened_by, opened_at,
                     created_at, updated_at)
                values (cast(? as uuid), cast(? as uuid), ?, ?, ?, cast(? as uuid), now(), now(), now())
                """, id.toString(), orderId.toString(), type, status, description,
                openedBy.toString());
        return id;
    }
}
