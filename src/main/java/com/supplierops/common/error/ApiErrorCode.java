package com.supplierops.common.error;

/**
 * Codici di errore stabili esposti nel campo {@code code} dei {@code ProblemDetail}.
 *
 * <p>Il codice è pensato per il client (SPA, test, integrazioni): lo status HTTP indica la classe
 * dell'errore, il codice identifica il caso preciso. È un valore stabile e non dipende dal testo
 * del messaggio, che può cambiare o essere tradotto.</p>
 */
public enum ApiErrorCode {

    /** Input non valido secondo Bean Validation o regole di formato. */
    VALIDATION_FAILED("validation_failed"),

    /** Corpo della richiesta assente, JSON malformato o tipo non convertibile. */
    MALFORMED_REQUEST("malformed_request"),

    /** Email o password non corrette, oppure utente disattivato: indistinguibili per il client. */
    INVALID_CREDENTIALS("invalid_credentials"),

    /** Refresh token inesistente, scaduto, revocato o appartenente a un utente disattivato. */
    INVALID_REFRESH_TOKEN("invalid_refresh_token"),

    /** Richiesta senza autenticazione valida (generato dai filtri di sicurezza). */
    UNAUTHORIZED("unauthorized"),

    /** Autenticato ma senza il ruolo necessario (generato dai filtri di sicurezza). */
    ACCESS_DENIED("access_denied"),

    /** Risorsa inesistente o percorso non mappato. */
    NOT_FOUND("not_found"),

    /** Metodo HTTP non supportato dal percorso. */
    METHOD_NOT_ALLOWED("method_not_allowed"),

    /** Email già registrata (anche in caso di violazione del vincolo unico). */
    EMAIL_ALREADY_EXISTS("email_already_exists"),

    /** Partita IVA già presente in anagrafica, anche scritta con spazi o maiuscole diverse. */
    SUPPLIER_VAT_ALREADY_EXISTS("supplier_vat_already_exists"),

    /** SKU già presente in catalogo. */
    PRODUCT_SKU_ALREADY_EXISTS("product_sku_already_exists"),

    /** Un fornitore ha già un contatto primario e il vincolo del database impedisce il secondo. */
    DUPLICATE_PRIMARY_CONTACT("duplicate_primary_contact"),

    /** Conflitto generico su un vincolo di integrità. */
    CONFLICT("conflict"),

    /** Password che non rispetta la policy di lunghezza. */
    WEAK_PASSWORD("weak_password"),

    /** La password attuale fornita per il cambio password non è corretta. */
    INVALID_CURRENT_PASSWORD("invalid_current_password"),

    /** Errore non previsto: il dettaglio interno resta nei log, non nella risposta. */
    INTERNAL_ERROR("internal_error");

    private final String code;

    ApiErrorCode(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
