package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        jdbcTemplate.execute("truncate table supplier_contact, supplier, product");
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

        // Flyway stesso conferma che non resta nulla da applicare.
        MigrationInfo current = flyway.info().current();
        assertThat(current).isNotNull();
        assertThat(current.getVersion().getVersion()).isEqualTo("3");
        assertThat(flyway.info().pending()).isEmpty();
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
}
