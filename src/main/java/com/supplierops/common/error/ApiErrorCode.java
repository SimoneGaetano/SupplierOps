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

    /** La richiesta di offerta non ammette la transizione di stato richiesta. */
    INVALID_STATE_TRANSITION("invalid_state_transition"),

    /** Righe, fornitori invitati e scadenza si modificano solo finché la richiesta è in bozza. */
    RFQ_NOT_EDITABLE("rfq_not_editable"),

    /** L'invio non è possibile: mancano le righe, i destinatari o una scadenza valida. */
    RFQ_NOT_SENDABLE("rfq_not_sendable"),

    /** Lo stesso prodotto compare due volte nella richiesta di offerta. */
    DUPLICATE_RFQ_LINE("duplicate_rfq_line"),

    /** Lo stesso fornitore compare due volte tra i destinatari della richiesta di offerta. */
    DUPLICATE_RFQ_INVITED_SUPPLIER("duplicate_rfq_invited_supplier"),

    /** Il fornitore invitato è disattivato e non può ricevere la richiesta di offerta. */
    INACTIVE_SUPPLIER("inactive_supplier"),

    /** Il fornitore indicato non è fra i destinatari della richiesta di offerta. */
    SUPPLIER_NOT_INVITED("supplier_not_invited"),

    /** Il fornitore ha già un'offerta per questa richiesta di offerta. */
    OFFER_ALREADY_EXISTS("offer_already_exists"),

    /** Righe, nota e validità si modificano solo mentre l'offerta è una bozza. */
    OFFER_NOT_EDITABLE("offer_not_editable"),

    /** L'offerta non copre tutte le righe della richiesta o le manca la validità. */
    OFFER_INCOMPLETE("offer_incomplete"),

    /** L'offerta è scaduta: non si presenta e non si seleziona. */
    OFFER_EXPIRED("offer_expired"),

    /** La richiesta di offerta non è in uno stato o in un tempo in cui accetta risposte. */
    RFQ_NOT_ACCEPTING_OFFERS("rfq_not_accepting_offers"),

    /** La stessa riga della richiesta è quotata due volte nella stessa offerta. */
    DUPLICATE_OFFER_LINE("duplicate_offer_line"),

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
