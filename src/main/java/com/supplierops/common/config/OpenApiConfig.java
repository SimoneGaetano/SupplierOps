package com.supplierops.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Descrizione OpenAPI dell'API reale.
 *
 * <p>Lo schema di sicurezza {@code bearer} è dichiarato una volta a livello globale: Swagger UI
 * mostra il pulsante <em>Authorize</em> e inoltra l'access token come
 * {@code Authorization: Bearer …}. I gruppi sono documentati con i tag dei controller; la
 * documentazione espone solo le rotte {@code /api/v1/**}, non gli endpoint actuator o di test.</p>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI supplierOpsOpenApi(@Value("${info.app.version:0.1.0}") String version) {
        return new OpenAPI()
                .info(new Info()
                        .title("SupplierOps API")
                        .version(version)
                        .description("""
                                Backend per il processo di procurement: fornitori, catalogo prodotti,
                                richieste di offerta, offerte e confronto, ordini con approvazione,
                                consegne, incidenti e KPI per fornitore.
                                Le API sono versionate sotto /api/v1 e usano errori Problem Details.
                                """)
                        .contact(new Contact()
                                .name("SupplierOps")
                                .url("https://github.com/SimoneGaetano/SupplierOps")))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Access token JWT ottenuto da POST /api/v1/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
