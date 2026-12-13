package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.RefreshToken;
import com.supplierops.user.domain.RefreshTokenRevokedReason;
import com.supplierops.user.repository.RefreshTokenRepository;
import com.supplierops.user.service.RefreshTokenService;

/**
 * Pulizia dei refresh token: il metodo del service, chiamato direttamente.
 *
 * <p>Il job è disattivato nei test: qui si costruiscono righe con scadenze e revoche diverse e si
 * verifica che restino solo quelle non ancora vecchie. Nessuna attesa e nessuna schedulazione.</p>
 */
class RefreshTokenPurgeIntegrationTest extends AbstractApiIntegrationTest {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private Clock clock;

    @Test
    void staleTokensAreDeletedAndValidOnesRemain() {
        UUID userId = createUser("purge@example.com", com.supplierops.user.domain.UserRole.BUYER).getId();
        Instant now = clock.instant();

        RefreshToken valid = token(userId, now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(1)));
        RefreshToken expiredOld = token(userId, now.minus(Duration.ofDays(40)), now.minus(Duration.ofDays(31)));
        RefreshToken expiredRecent = token(userId, now.minus(Duration.ofDays(10)), now.minus(Duration.ofDays(2)));

        RefreshToken revokedOld = token(userId, now.minus(Duration.ofDays(40)), now.plus(Duration.ofDays(1)));
        revokedOld.revoke(now.minus(Duration.ofDays(31)), RefreshTokenRevokedReason.LOGOUT, null);

        RefreshToken revokedRecent = token(userId, now.minus(Duration.ofDays(10)), now.minus(Duration.ofDays(1)));
        revokedRecent.revoke(now.minus(Duration.ofDays(5)), RefreshTokenRevokedReason.LOGOUT, null);

        refreshTokenRepository.saveAll(List.of(valid, expiredOld, expiredRecent, revokedOld, revokedRecent));

        int deleted = refreshTokenService.purgeStaleTokens();

        assertThat(deleted).isEqualTo(2);
        List<UUID> remaining = refreshTokenRepository.findAll().stream().map(RefreshToken::getId).toList();
        assertThat(remaining).containsExactlyInAnyOrder(valid.getId(), expiredRecent.getId(),
                revokedRecent.getId());
        assertThat(remaining).doesNotContain(expiredOld.getId(), revokedOld.getId());
    }

    private static RefreshToken token(UUID userId, Instant issuedAt, Instant expiresAt) {
        return new RefreshToken(UUID.randomUUID(), userId, "hash-" + UUID.randomUUID(),
                UUID.randomUUID(), issuedAt, expiresAt);
    }
}
