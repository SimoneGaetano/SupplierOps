package com.supplierops.user.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Job giornaliero di pulizia dei refresh token non più utilizzabili.
 *
 * <p>Il metodo di cancellazione vive in {@link RefreshTokenService} ed è testato direttamente: il
 * job è soltanto il grilletto temporizzato. Nei test il bean è disattivato con
 * {@code supplierops.security.refresh-token-purge.enabled=false}, così una schedulazione non può
 * cancellare dati mentre una classe costruisce il proprio dataset.</p>
 */
@Component
@ConditionalOnProperty(name = "supplierops.security.refresh-token-purge.enabled",
        havingValue = "true", matchIfMissing = true)
public class RefreshTokenPurgeJob {

    private static final Logger LOGGER = LoggerFactory.getLogger(RefreshTokenPurgeJob.class);

    private final RefreshTokenService refreshTokenService;

    public RefreshTokenPurgeJob(RefreshTokenService refreshTokenService) {
        this.refreshTokenService = refreshTokenService;
    }

    @Scheduled(cron = "${supplierops.security.refresh-token-purge.cron:0 30 3 * * *}")
    public void purge() {
        int deleted = refreshTokenService.purgeStaleTokens();
        if (deleted > 0) {
            LOGGER.info("security_event=refresh_tokens_purged count={}", deleted);
        }
    }
}
