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

    /** Token CSRF assente o diverso dal cookie: il refresh o il logout web vengono rifiutati. */
    INVALID_CSRF_TOKEN("invalid_csrf_token"),

    /** Risorsa inesistente o percorso non mappato. */
    NOT_FOUND("not_found"),

    /** Metodo HTTP non supportato dal percorso. */
    METHOD_NOT_ALLOWED("method_not_allowed"),

    /** Content-Type della richiesta non gestito dal percorso (es. testo su un endpoint JSON). */
    UNSUPPORTED_MEDIA_TYPE("unsupported_media_type"),

    /** Troppi tentativi di login per la stessa coppia IP+email nella finestra. */
    TOO_MANY_ATTEMPTS("too_many_attempts"),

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

    /** Un ordine nasce solo da un'offerta selezionata: l'offerta indicata non lo è. */
    OFFER_NOT_SELECTED("offer_not_selected"),

    /** L'offerta ha già prodotto un ordine: la coppia è protetta anche da un vincolo unico. */
    ORDER_ALREADY_EXISTS("order_already_exists"),

    /** Chi ha creato l'ordine non può approvarlo: la separazione dei compiti è una regola. */
    SELF_APPROVAL_FORBIDDEN("self_approval_forbidden"),

    /** Un amministratore non può disattivare il proprio account. */
    SELF_DEACTIVATION_FORBIDDEN("self_deactivation_forbidden"),

    /** L'operazione lascerebbe il sistema senza amministratori attivi. */
    LAST_ADMIN_PROTECTED("last_admin_protected"),

    /** Il rifiuto di un ordine richiede una motivazione non vuota. */
    REJECTION_REASON_REQUIRED("rejection_reason_required"),

    /** L'ordine non ha righe o non è nello stato da cui si sottopone ad approvazione. */
    ORDER_NOT_SUBMITTABLE("order_not_submittable"),

    /** I totali memorizzati non corrispondono alle righe: il documento non è affidabile. */
    ORDER_TOTALS_MISMATCH("order_totals_mismatch"),

    /** Si consegna solo su un ordine approvato: ogni altro stato rifiuta la registrazione. */
    ORDER_NOT_DELIVERABLE("order_not_deliverable"),

    /** L'ordine ha consegne registrate: annullarlo contraddirebbe un fatto già avvenuto. */
    ORDER_HAS_DELIVERIES("order_has_deliveries"),

    /** La quantità cumulata supererebbe quella ordinata: nessuna tolleranza, nessuna scrittura. */
    QUANTITY_EXCEEDS_ORDERED("quantity_exceeds_ordered"),

    /** La chiusura di un incidente richiede una nota non vuota. */
    RESOLUTION_NOTE_REQUIRED("resolution_note_required"),

    /** Conflitto generico su un vincolo di integrità. */
    CONFLICT("conflict"),

    /** Il documento è stato modificato da un'altra operazione: rileggere e ritentare. */
    VERSION_CONFLICT("version_conflict"),

    /** Chiave di idempotenza dell'intake già usata con un corpo diverso: nessuna sovrascrittura. */
    IDEMPOTENCY_KEY_REUSED("idempotency_key_reused"),

    /** Dati di intake incoerenti con il dominio: elenco completo dei problemi, nessuna scrittura. */
    INTAKE_VALIDATION_FAILED("intake_validation_failed"),

    /** L'endpoint di intake non ha una chiave configurata e non accetta chiamate. */
    INTAKE_NOT_CONFIGURED("intake_not_configured"),

    /** Il ponte della sezione «Intake da PDF» non ha un webhook n8n configurato su questo server. */
    INTAKE_BRIDGE_NOT_CONFIGURED("intake_bridge_not_configured"),

    /** Il servizio n8n del ponte non è raggiungibile o ha risposto in modo inatteso. */
    INTAKE_BRIDGE_UNAVAILABLE("intake_bridge_unavailable"),

    /** PDF valido ma rifiutato dal workflow (per esempio non è fra i campioni riconosciuti). */
    INTAKE_DOCUMENT_NOT_ACCEPTED("intake_document_not_accepted"),

    /** L'assistente in sola lettura non ha un modello configurato su questo server. */
    ASSISTANT_NOT_CONFIGURED("assistant_not_configured"),

    /** Il provider del modello dell'assistente non è raggiungibile o ha risposto in modo inatteso. */
    ASSISTANT_UNAVAILABLE("assistant_unavailable"),

    /** Il file caricato supera il limite consentito (1 MB per il ponte, limite multipart). */
    PAYLOAD_TOO_LARGE("payload_too_large"),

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
