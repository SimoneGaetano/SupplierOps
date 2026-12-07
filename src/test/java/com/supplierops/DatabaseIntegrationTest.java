package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where success = false", Integer.class)).isZero();

        // Le tre tabelle di M2 esistono nel database reale.
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                 where table_schema = 'public' and table_name in ('app_user', 'user_roles', 'refresh_token')
                """, Integer.class)).isEqualTo(3);

        // Flyway stesso conferma che non resta nulla da applicare.
        MigrationInfo current = flyway.info().current();
        assertThat(current).isNotNull();
        assertThat(current.getVersion().getVersion()).isEqualTo("2");
        assertThat(flyway.info().pending()).isEmpty();
    }
}
