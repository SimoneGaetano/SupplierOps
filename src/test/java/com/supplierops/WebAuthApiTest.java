package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.supplierops.support.AbstractApiIntegrationTest;
import com.supplierops.user.domain.UserRole;

/**
 * Sessione web della SPA: refresh in cookie HttpOnly, access token nel corpo, CSRF a doppio invio.
 *
 * <p>Le richieste passano da HTTP vero e i cookie vengono rimandati a mano: il client HTTP dei
 * test non è un browser e non applica le regole dei cookie ({@code Secure} su http, percorso), che
 * qui sono parte di ciò che si vuole verificare sugli header {@code Set-Cookie}. Il cookie del
 * refresh non compare mai nel corpo della risposta.</p>
 */
class WebAuthApiTest extends AbstractApiIntegrationTest {

    private static final String EMAIL = "web-buyer@example.com";
    private static final String REFRESH_COOKIE = "supplierops_refresh";
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    @Test
    void loginSetsTheRefreshCookieAndReturnsOnlyTheAccessToken() {
        createUser(EMAIL, UserRole.BUYER);

        ApiResponse response = webLogin(EMAIL, DEFAULT_PASSWORD);

        assertThat(response.status()).as("corpo: %s", response.body()).isEqualTo(200);
        assertThat(response.json().get("accessToken").asString()).isNotBlank();
        assertThat(response.json().get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(response.json().get("expiresIn").asLong()).isPositive();
        assertThat(response.json().has("refreshToken"))
                .as("il refresh token non deve comparire nel corpo")
                .isFalse();

        List<String> setCookies = response.headers().allValues("Set-Cookie");
        String refreshCookie = setCookie(setCookies, REFRESH_COOKIE);
        assertThat(refreshCookie)
                .isNotNull()
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Strict")
                .contains("Path=/api/v1/auth/web")
                .doesNotContain(CSRF_COOKIE);

        String csrfCookie = setCookie(setCookies, CSRF_COOKIE);
        assertThat(csrfCookie).isNotNull().contains("SameSite=Strict");
        assertThat(csrfCookie).as("il cookie CSRF è leggibile dal client").doesNotContain("HttpOnly");

        // L'access token emesso per il browser è un token normale per le API.
        ApiResponse me = get("/api/v1/auth/me", response.json().get("accessToken").asString());
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.json().get("email").asString()).isEqualTo(EMAIL);
    }

    @Test
    void refreshRotatesTheCookieAndIssuesANewAccessToken() {
        createUser(EMAIL, UserRole.BUYER);
        LoginCookies login = loginCookies();

        ApiResponse refreshed = webRefresh(login.refreshToken(), login.csrfToken());

        assertThat(refreshed.status()).as("corpo: %s", refreshed.body()).isEqualTo(200);
        assertThat(refreshed.json().get("accessToken").asString()).isNotBlank();
        assertThat(refreshed.json().has("refreshToken")).isFalse();
        assertThat(get("/api/v1/auth/me", refreshed.json().get("accessToken").asString()).status())
                .isEqualTo(200);

        String rotated = setCookie(refreshed.headers().allValues("Set-Cookie"), REFRESH_COOKIE);
        assertThat(rotated)
                .isNotNull()
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Strict")
                .contains("Path=/api/v1/auth/web");
        String rotatedValue = cookieValue(rotated);
        assertThat(rotatedValue).isNotBlank().isNotEqualTo(login.refreshToken());

        // Il refresh token precedente è stato ruotato: non vale più.
        ApiResponse reused = webRefresh(login.refreshToken(), login.csrfToken());
        assertThat(reused.status()).isEqualTo(401);
        assertThat(reused.code()).isEqualTo("invalid_refresh_token");
    }

    @Test
    void refreshAndLogoutRequireTheCsrfToken() {
        createUser(EMAIL, UserRole.BUYER);
        LoginCookies login = loginCookies();
        String cookieHeader = cookieHeader(login.refreshToken(), login.csrfToken());

        // Senza header CSRF: rifiutato prima del controller, anche se il cookie del refresh è valido.
        ApiResponse missing = requestWithHeaders("POST", "/api/v1/auth/web/refresh", null,
                Map.of("Cookie", cookieHeader));
        assertThat(missing.status()).isEqualTo(403);
        assertThat(missing.isProblemJson()).isTrue();
        assertThat(missing.code()).isEqualTo("invalid_csrf_token");

        // Con un token diverso da quello del cookie: stesso rifiuto.
        ApiResponse wrong = requestWithHeaders("POST", "/api/v1/auth/web/refresh", null,
                Map.of("Cookie", cookieHeader, CSRF_HEADER, "token-sbagliato"));
        assertThat(wrong.status()).isEqualTo(403);
        assertThat(wrong.code()).isEqualTo("invalid_csrf_token");

        // Logout senza CSRF: rifiutato e la sessione resta valida.
        ApiResponse logoutWithoutCsrf = requestWithHeaders("POST", "/api/v1/auth/web/logout", null,
                Map.of("Cookie", cookieHeader));
        assertThat(logoutWithoutCsrf.status()).isEqualTo(403);
        assertThat(logoutWithoutCsrf.code()).isEqualTo("invalid_csrf_token");
        assertThat(webRefresh(login.refreshToken(), login.csrfToken()).status()).isEqualTo(200);
    }

    @Test
    void logoutRevokesTheFamilyClearsTheCookieAndAnswers204() {
        createUser(EMAIL, UserRole.BUYER);
        LoginCookies login = loginCookies();
        String cookieHeader = cookieHeader(login.refreshToken(), login.csrfToken());

        ApiResponse logout = requestWithHeaders("POST", "/api/v1/auth/web/logout", null,
                Map.of("Cookie", cookieHeader, CSRF_HEADER, login.csrfToken()));

        assertThat(logout.status()).isEqualTo(204);
        List<String> setCookies = logout.headers().allValues("Set-Cookie");
        String clearedRefresh = setCookie(setCookies, REFRESH_COOKIE);
        assertThat(clearedRefresh)
                .isNotNull()
                .contains(REFRESH_COOKIE + "=;")
                .contains("Max-Age=0")
                .contains("Path=/api/v1/auth/web");
        // Il cookie CSRF viene scartato anche lui: il contenitore lo rende come scadenza passata
        // (Expires nel 1970), che è il modo con cui il browser lo elimina.
        assertThat(setCookie(setCookies, CSRF_COOKIE))
                .as("anche il cookie CSRF viene scartato; Set-Cookie: %s", setCookies)
                .isNotNull()
                .contains(CSRF_COOKIE + "=;")
                .contains("Expires=Thu, 01 Jan 1970");

        // La famiglia è revocata: il refresh con il vecchio cookie non funziona più.
        ApiResponse afterLogout = webRefresh(login.refreshToken(), login.csrfToken());
        assertThat(afterLogout.status()).isEqualTo(401);
        assertThat(afterLogout.code()).isEqualTo("invalid_refresh_token");
    }

    @Test
    void refreshWithoutTheCookieIsUnauthorizedEvenWithAValidCsrfToken() {
        ApiResponse bootstrap = get("/api/v1/auth/web/csrf", null);
        assertThat(bootstrap.status()).isEqualTo(204);
        String csrfCookie = setCookie(bootstrap.headers().allValues("Set-Cookie"), CSRF_COOKIE);
        assertThat(csrfCookie).isNotNull().doesNotContain("HttpOnly");
        String csrfToken = cookieValue(csrfCookie);

        ApiResponse refresh = requestWithHeaders("POST", "/api/v1/auth/web/refresh", null,
                Map.of("Cookie", CSRF_COOKIE + "=" + csrfToken, CSRF_HEADER, csrfToken));

        assertThat(refresh.status()).isEqualTo(401);
        assertThat(refresh.code()).isEqualTo("invalid_refresh_token");
    }

    @Test
    void failedLoginIsUnauthorizedAndSetsNoSessionCookie() {
        createUser(EMAIL, UserRole.BUYER);

        ApiResponse wrongPassword = webLogin(EMAIL, "password-sbagliata");

        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(wrongPassword.code()).isEqualTo("invalid_credentials");
        assertThat(setCookie(wrongPassword.headers().allValues("Set-Cookie"), REFRESH_COOKIE))
                .isNull();
    }

    @Test
    void legacyTokenInBodyEndpointsAreUnchanged() {
        createUser(EMAIL, UserRole.BUYER);

        ApiResponse legacy = login(EMAIL, DEFAULT_PASSWORD);

        assertThat(legacy.status()).isEqualTo(200);
        assertThat(legacy.json().get("refreshToken").asString()).isNotBlank();
        assertThat(legacy.headers().allValues("Set-Cookie"))
                .as("il login storico non usa cookie")
                .isEmpty();
    }

    private ApiResponse webLogin(String email, String password) {
        return post("/api/v1/auth/web/login",
                body(Map.of("email", email, "password", password)), null);
    }

    private ApiResponse webRefresh(String refreshToken, String csrfToken) {
        return requestWithHeaders("POST", "/api/v1/auth/web/refresh", null,
                Map.of("Cookie", cookieHeader(refreshToken, csrfToken), CSRF_HEADER, csrfToken));
    }

    private LoginCookies loginCookies() {
        ApiResponse response = webLogin(EMAIL, DEFAULT_PASSWORD);
        assertThat(response.status()).as("corpo: %s", response.body()).isEqualTo(200);
        List<String> setCookies = response.headers().allValues("Set-Cookie");
        return new LoginCookies(cookieValue(setCookie(setCookies, REFRESH_COOKIE)),
                cookieValue(setCookie(setCookies, CSRF_COOKIE)));
    }

    private static String cookieHeader(String refreshToken, String csrfToken) {
        return REFRESH_COOKIE + "=" + refreshToken + "; " + CSRF_COOKIE + "=" + csrfToken;
    }

    private static String setCookie(List<String> setCookies, String name) {
        return setCookies.stream()
                .filter(cookie -> cookie.startsWith(name + "="))
                .findFirst()
                .orElse(null);
    }

    private static String cookieValue(String setCookie) {
        assertThat(setCookie).as("Set-Cookie mancante").isNotNull();
        int nameEnd = setCookie.indexOf('=');
        int valueEnd = setCookie.indexOf(';');
        return setCookie.substring(nameEnd + 1, valueEnd < 0 ? setCookie.length() : valueEnd);
    }

    private record LoginCookies(String refreshToken, String csrfToken) {
    }
}
