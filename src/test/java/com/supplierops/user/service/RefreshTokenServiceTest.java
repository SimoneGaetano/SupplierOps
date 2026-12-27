package com.supplierops.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.supplierops.common.security.RefreshTokenGenerator;
import com.supplierops.common.security.SecurityEventLogger;
import com.supplierops.common.security.SecurityProperties;
import com.supplierops.user.domain.RefreshToken;
import com.supplierops.user.domain.RefreshTokenRevokedReason;
import com.supplierops.user.repository.RefreshTokenRepository;

/**
 * Rotazione e reuse detection senza database (repository mockato).
 *
 * <p>I test fissano le due proprietà più importanti del ciclo di vita del refresh token: la rotazione
 * revoca il token presentato e collega il sostituto; il riuso di un token revocato revoca l'intera
 * famiglia. Il caso di successo <em>non</em> lancia eccezioni, così la revoca della famiglia può
 * essere committata prima che il chiamante risponda 401.</p>
 */
@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T10:00:00Z");
    private static final String RAW_OLD_TOKEN = "vecchio-token-in-chiaro";

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private SecurityEventLogger securityEvents;

    private RefreshTokenGenerator generator;
    private RefreshTokenService service;
    private UUID userId;
    private UUID familyId;

    @BeforeEach
    void setUp() {
        generator = new RefreshTokenGenerator();
        SecurityProperties properties = new SecurityProperties(
                new SecurityProperties.Jwt("segreto-di-test-lungo-almeno-32-byte", "supplierops", "supplierops-api"),
                Duration.ofMinutes(15), Duration.ofDays(7), Duration.ofSeconds(60));
        service = new RefreshTokenService(repository, generator, properties, securityEvents,
                Clock.fixed(NOW, ZoneOffset.UTC));
        userId = UUID.randomUUID();
        familyId = UUID.randomUUID();
    }

    @Test
    void issueStoresOnlyTheHashWithSevenDayExpiry() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);

        var issued = service.issue(userId, familyId, "Mozilla/5.0 (TestBrowser/1.0)");

        verify(repository).save(captor.capture());
        RefreshToken saved = captor.getValue();
        assertThat(saved.getTokenHash()).hasSize(64).isEqualTo(generator.hash(issued.rawToken()));
        assertThat(saved.getTokenHash()).isNotEqualTo(issued.rawToken());
        assertThat(saved.getFamilyId()).isEqualTo(familyId);
        assertThat(saved.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(saved.isRevoked()).isFalse();
        assertThat(saved.getUserAgent()).isEqualTo("Mozilla/5.0 (TestBrowser/1.0)");
        assertThat(saved.getLastUsedAt()).isEqualTo(NOW);
    }

    @Test
    void rotateRevokesPresentedTokenAndLinksReplacement() {
        RefreshToken current = validToken();
        when(repository.findByTokenHashForUpdate(generator.hash(RAW_OLD_TOKEN)))
                .thenReturn(Optional.of(current));

        var rotated = service.rotate(RAW_OLD_TOKEN, null);

        assertThat(rotated).isPresent();
        assertThat(rotated.get().familyId()).isEqualTo(familyId);
        assertThat(rotated.get().userId()).isEqualTo(userId);
        assertThat(rotated.get().expiresAt()).isEqualTo(current.getExpiresAt());

        assertThat(current.isRevoked()).isTrue();
        assertThat(current.getRevokedReason()).isEqualTo(RefreshTokenRevokedReason.ROTATED);
        assertThat(current.getReplacedByTokenId()).isNotNull();
        assertThat(current.getLastUsedAt()).isEqualTo(NOW);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        RefreshToken replacement = captor.getValue();
        assertThat(replacement.getId()).isEqualTo(current.getReplacedByTokenId());
        assertThat(replacement.getFamilyId()).isEqualTo(familyId);
        assertThat(replacement.getTokenHash()).isEqualTo(generator.hash(rotated.get().rawToken()));
        assertThat(replacement.getExpiresAt()).isEqualTo(current.getExpiresAt());
        assertThat(replacement.getLastUsedAt()).isEqualTo(NOW);
    }

    @Test
    void rotateKeepsTheSessionLabelAndUpdatesItWhenTheClientSendsANewOne() {
        RefreshToken current = validToken();
        current.labelWith("VecchioBrowser/1.0");
        when(repository.findByTokenHashForUpdate(generator.hash(RAW_OLD_TOKEN)))
                .thenReturn(Optional.of(current));

        service.rotate(RAW_OLD_TOKEN, "NuovoBrowser/2.0");

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getUserAgent()).isEqualTo("NuovoBrowser/2.0");
        assertThat(current.getUserAgent()).isEqualTo("VecchioBrowser/1.0");
    }

    @Test
    void reuseOfRevokedTokenRevokesTheWholeFamily() {
        RefreshToken revoked = new RefreshToken(UUID.randomUUID(), userId, generator.hash(RAW_OLD_TOKEN),
                familyId, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(6)));
        revoked.revoke(NOW.minusSeconds(30), RefreshTokenRevokedReason.ROTATED, UUID.randomUUID());
        when(repository.findByTokenHashForUpdate(generator.hash(RAW_OLD_TOKEN)))
                .thenReturn(Optional.of(revoked));
        when(repository.revokeFamily(familyId, RefreshTokenRevokedReason.REUSE_DETECTED, NOW)).thenReturn(1);

        Optional<RefreshTokenService.RotatedRefreshToken> result = service.rotate(RAW_OLD_TOKEN, null);

        assertThat(result).isEmpty();
        verify(repository).revokeFamily(familyId, RefreshTokenRevokedReason.REUSE_DETECTED, NOW);
        verify(securityEvents).refreshTokenReuseDetected(userId, familyId);
        verify(repository, never()).save(any());
    }

    @Test
    void expiredTokenReturnsEmptyWithoutWriting() {
        RefreshToken expired = new RefreshToken(UUID.randomUUID(), userId, generator.hash(RAW_OLD_TOKEN),
                familyId, NOW.minus(Duration.ofDays(8)), NOW.minus(Duration.ofSeconds(1)));
        when(repository.findByTokenHashForUpdate(generator.hash(RAW_OLD_TOKEN)))
                .thenReturn(Optional.of(expired));

        assertThat(service.rotate(RAW_OLD_TOKEN, null)).isEmpty();
        verify(repository, never()).save(any());
    }

    @Test
    void unknownTokenReturnsEmpty() {
        when(repository.findByTokenHashForUpdate(generator.hash("token-inesistente")))
                .thenReturn(Optional.empty());

        assertThat(service.rotate("token-inesistente", null)).isEmpty();
    }

    @Test
    void logoutRevokesTheFamilyWithLogoutReason() {
        RefreshToken current = validToken();
        when(repository.findByTokenHash(generator.hash(RAW_OLD_TOKEN))).thenReturn(Optional.of(current));
        when(repository.revokeFamily(familyId, RefreshTokenRevokedReason.LOGOUT, NOW)).thenReturn(1);

        assertThat(service.revokeFamilyByToken(RAW_OLD_TOKEN)).isTrue();
        verify(repository).revokeFamily(familyId, RefreshTokenRevokedReason.LOGOUT, NOW);
    }

    private RefreshToken validToken() {
        return new RefreshToken(UUID.randomUUID(), userId, generator.hash(RAW_OLD_TOKEN),
                familyId, NOW.minus(Duration.ofHours(1)), NOW.plus(Duration.ofDays(6)));
    }
}

