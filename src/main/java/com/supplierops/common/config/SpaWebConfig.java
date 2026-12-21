package com.supplierops.common.config;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serve la SPA costruita da Vite (cartella {@code dist}) e fa da fallback per le sue rotte.
 *
 * <p>I file statici stanno in {@code classpath:/spa/}: nel repository quella cartella non esiste,
 * la riempie la fase Node dell'immagine Docker con il risultato di {@code npm run build}. Il
 * fallback su {@code index.html} serve alle rotte del browser ({@code /login}, {@code /search},
 * {@code /suppliers/<id>}): chi ricarica la pagina deve ricevere l'applicazione, non un 404.</p>
 *
 * <p>Il fallback non deve mai catturare le API né la documentazione: i percorsi {@code /api/**},
 * {@code /actuator/**}, {@code /swagger-ui/**}, {@code /v3/api-docs/**} e {@code /error} restano
 * risorse mancanti (404 nel formato {@code ProblemDetail} dell'API), così un errore dell'API non
 * diventa HTML. Anche una richiesta con estensione di file (un asset, una favicon) non cade su
 * {@code index.html}: se il file non c'è, è un 404.</p>
 *
 * <p>Cache: {@code index.html} senza cache lunga (deve essere riletto a ogni deploy), gli asset con
 * il nome che contiene l'hash (cartella {@code /assets/}) per un anno.</p>
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    /** Posizione della SPA nel classpath: la popola la build del frontend. */
    static final String SPA_LOCATION = "classpath:/spa/";

    private static final String INDEX = "index.html";

    /** Prefissi che appartengono all'API o alla documentazione e non ricadono su index.html. */
    private static final List<String> RESERVED_PREFIXES = List.of(
            "api/", "actuator/", "swagger-ui/", "swagger-ui.html", "v3/api-docs", "error");

    /**
     * La radice non arriva al risolutore dei file: il percorso vuoto è scartato come non valido dal
     * gestore delle risorse. Un forward esplicito su {@code /index.html} serve la pagina iniziale
     * della SPA senza toccare il resto.
     */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(SPA_LOCATION + "assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic());
        registry.addResourceHandler("/**")
                .addResourceLocations(SPA_LOCATION)
                .setCacheControl(CacheControl.noCache())
                .resourceChain(true)
                .addResolver(new SpaFallbackResourceResolver());
    }

    /** Risolve il file richiesto e, per le rotte della SPA, restituisce {@code index.html}. */
    static final class SpaFallbackResourceResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            if (resourcePath == null || resourcePath.isEmpty() || "/".equals(resourcePath)) {
                return index(location);
            }
            Resource resource = super.getResource(resourcePath, location);
            if (resource != null && resource.exists()) {
                return resource;
            }
            if (isReserved(resourcePath) || looksLikeFile(resourcePath)) {
                return null;
            }
            return index(location);
        }

        private Resource index(Resource location) throws IOException {
            return super.getResource(INDEX, location);
        }

        private static boolean isReserved(String resourcePath) {
            return RESERVED_PREFIXES.stream().anyMatch(resourcePath::startsWith);
        }

        private static boolean looksLikeFile(String resourcePath) {
            int lastSlash = resourcePath.lastIndexOf('/');
            String lastSegment = lastSlash >= 0 ? resourcePath.substring(lastSlash + 1) : resourcePath;
            return lastSegment.contains(".");
        }
    }
}
