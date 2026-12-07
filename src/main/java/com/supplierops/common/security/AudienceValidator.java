package com.supplierops.common.security;

import java.util.List;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Verifica che il claim {@code aud} contenga l'audience attesa dal servizio.
 *
 * <p>Firma e scadenza non bastano: un token emesso per un altro servizio con lo stesso segreto
 * (configurazione errata, ambiente condiviso) non deve essere accettato. Il validator rifiuta
 * anche i token privi di {@code aud}.</p>
 */
public final class AudienceValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error MISSING_AUDIENCE =
            new OAuth2Error("invalid_token", "Il claim aud non contiene l'audience attesa", null);

    private final String expectedAudience;

    public AudienceValidator(String expectedAudience) {
        this.expectedAudience = expectedAudience;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        List<String> audiences = token.getAudience();
        if (audiences != null && audiences.contains(expectedAudience)) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(MISSING_AUDIENCE);
    }
}
