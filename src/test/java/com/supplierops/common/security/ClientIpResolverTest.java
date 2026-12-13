package com.supplierops.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Verifica la scelta dell'IP usato dal rate limit del login.
 *
 * <p>Il punto delicato è la direzione della catena: {@code X-Forwarded-For} è
 * {@code client, proxy1, proxy2} e il primo valore è quello che il client può inventare. Con un
 * proxy fidato si legge il valore più a destra, cioè quello aggiunto dal proxy; senza proxy si usa
 * sempre l'IP del socket.</p>
 */
class ClientIpResolverTest {

    private static final String SOCKET_IP = "10.0.0.5";

    @Test
    void usesTheSocketAddressWhenForwardedHeadersAreNotTrusted() {
        HttpServletRequest request = request("203.0.113.9, 10.0.0.5");

        assertThat(ClientIpResolver.resolve(request, false, 1)).isEqualTo(SOCKET_IP);
    }

    @Test
    void readsTheRightmostAddressAddedByOneTrustedProxy() {
        HttpServletRequest request = request("203.0.113.9, 198.51.100.7");

        // 203.0.113.9 è il valore inviato dal client (falsificabile); 198.51.100.7 lo ha
        // aggiunto il proxy e quindi è l'IP che il proxy ha osservato.
        assertThat(ClientIpResolver.resolve(request, true, 1)).isEqualTo("198.51.100.7");
    }

    @Test
    void skipsTwoTrustedProxiesFromTheRight() {
        HttpServletRequest request = request("203.0.113.9, 198.51.100.7, 10.0.0.5");

        assertThat(ClientIpResolver.resolve(request, true, 2)).isEqualTo("198.51.100.7");
    }

    @Test
    void fallsBackToTheSocketWhenTheHeaderIsMissingOrBlank() {
        assertThat(ClientIpResolver.resolve(request(null), true, 1)).isEqualTo(SOCKET_IP);
        assertThat(ClientIpResolver.resolve(request("   "), true, 1)).isEqualTo(SOCKET_IP);
    }

    private static HttpServletRequest request(String forwardedFor) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn(SOCKET_IP);
        when(request.getHeader("X-Forwarded-For")).thenReturn(forwardedFor);
        return request;
    }
}
