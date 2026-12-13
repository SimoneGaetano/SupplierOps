package com.supplierops.common.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Determina l'IP da usare come parte della chiave del rate limit del login.
 *
 * <p>Dietro un reverse proxy {@code request.getRemoteAddr()} è l'indirizzo del proxy, non quello
 * del client: senza correzione tutti i client condividerebbero lo stesso contatore. L'header
 * {@code X-Forwarded-For} contiene la catena di indirizzi, ma il primo valore è scritto dal client
 * e può essere falsificato. Si legge quindi il valore <strong>più a destra</strong> della catena,
 * cioè quello aggiunto dal proxy più vicino: con {@code trustedProxyCount = 1} è l'IP osservato da
 * Render, con {@code 2} il penultimo, e così via. Se l'header manca o è malformato si torna
 * all'IP del socket.</p>
 *
 * <p>La lettura è <strong>disattivata di default</strong>: in locale non c'è proxy e fidarsi di un
 * header inviato dal client renderebbe il rate limit aggirabile cambiando un valore a ogni
 * richiesta.</p>
 */
public final class ClientIpResolver {

    /** Nome dell'header standard usato dai reverse proxy per la catena di indirizzi. */
    private static final String FORWARDED_FOR = "X-Forwarded-For";

    private ClientIpResolver() {
    }

    /**
     * @param request richiesta HTTP in ingresso
     * @param trustForwardedFor se considerare {@code X-Forwarded-For}
     * @param trustedProxyCount numero di proxy fidati davanti all'applicazione
     * @return indirizzo del client, oppure l'IP del socket quando non è deducibile
     */
    public static String resolve(HttpServletRequest request, boolean trustForwardedFor,
                                 int trustedProxyCount) {
        String socketAddress = normalize(request.getRemoteAddr());
        if (!trustForwardedFor) {
            return socketAddress;
        }
        String header = request.getHeader(FORWARDED_FOR);
        if (header == null || header.isBlank()) {
            return socketAddress;
        }
        String[] chain = header.split(",");
        int hopsToSkip = Math.max(1, trustedProxyCount);
        int index = chain.length - hopsToSkip;
        if (index < 0) {
            index = 0;
        }
        String candidate = chain[index].trim();
        return candidate.isEmpty() ? socketAddress : candidate;
    }

    private static String normalize(String address) {
        return address == null || address.isBlank() ? "unknown" : address;
    }
}
