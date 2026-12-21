package com.supplierops.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

/**
 * Risolutore del fallback SPA: le rotte della pagina cadono su index.html, le API e i file no.
 *
 * <p>È un test del solo risolutore, senza contesto Spring: la stessa classe di prova
 * {@code spa/index.html} usata dai test HTTP.</p>
 */
class SpaWebConfigTest {

    private final SpaWebConfig.SpaFallbackResourceResolver resolver =
            new SpaWebConfig.SpaFallbackResourceResolver();
    private final Resource location = new ClassPathResource("spa/");

    @Test
    void spaRoutesResolveToTheIndex() throws Exception {
        for (String path : new String[]{"", "/", "login", "search", "suppliers/abc"}) {
            Resource resource = resolver.getResource(path, location);
            assertThat(resource).as("percorso '%s'", path).isNotNull();
            assertThat(resource.exists()).isTrue();
            assertThat(resource.getFilename()).isEqualTo("index.html");
        }
    }

    @Test
    void apiActuatorSwaggerAndFilesAreNotSwallowed() throws Exception {
        for (String path : new String[]{"api/v1/unknown", "actuator/env", "swagger-ui/index.html",
                "v3/api-docs", "error", "assets/missing.js", "favicon.ico"}) {
            assertThat(resolver.getResource(path, location)).as("percorso '%s'", path).isNull();
        }
    }

    @Test
    void existingFilesAreServedAsTheyAre() throws Exception {
        Resource resource = resolver.getResource("index.html", location);

        assertThat(resource).isNotNull();
        assertThat(resource.exists()).isTrue();
    }
}
