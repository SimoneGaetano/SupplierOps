package com.supplierops.intake.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.supplierops.common.error.ApiFieldError;
import com.supplierops.intake.dto.IntakeOfferRequest;
import com.supplierops.intake.dto.IntakeOfferRequest.IntakeOfferLine;

import tools.jackson.databind.JsonNode;

/**
 * Legge il corpo di una chiamata di intake e <strong>elenca</strong> quello che non torna.
 *
 * <p>Il contratto di intake è stretto: sei campi ammessi, cinque obbligatori, righe identificate
 * dallo SKU. Il parser non si ferma al primo problema — riempie una lista che il chiamante
 * restituisce intera — perché chi invia il documento deve poter correggere tutto in un giro solo.
 * Per questo il corpo arriva come albero JSON invece che come DTO con Bean Validation: la
 * validazione sintattica di Spring risponde {@code 400} e non elenca insieme problemi di campi
 * diversi.</p>
 *
 * <p>Divisione dei compiti: qui stanno presenza, tipo e formato (testo, data ISO, prezzo numerico
 * con al massimo quattro decimali, giorni interi, campi non ammessi). I controlli di dominio —
 * prezzo maggiore di zero, tempi non negativi, valuta ammessa, richiesta in stato utile, copertura
 * delle righe — stanno nel service, che li aggiunge alla stessa lista.</p>
 *
 * <p>Un campo obbligatorio assente o {@code null} produce un problema e resta {@code null}: è il
 * caso in cui l'estrazione dichiara di non aver trovato il dato, e il contratto vuole che quel
 * silenzio diventi un rifiuto esplicito, non un valore di comodo.</p>
 */
@Component
public class IntakeOfferParser {

    /** Messaggio unico per un campo obbligatorio che il documento non dichiara. */
    static final String REQUIRED_MESSAGE =
            "Campo obbligatorio mancante o non determinato dall'estrazione";

    /** I soli campi ammessi dal contratto, oltre a {@code lines}. */
    private static final Set<String> ALLOWED_FIELDS =
            Set.of("rfqNumber", "supplierVatNumber", "currency", "validUntil", "note", "lines");

    /** I soli campi ammessi in una riga. */
    private static final Set<String> ALLOWED_LINE_FIELDS =
            Set.of("sku", "unitPrice", "leadTimeDays", "note");

    /**
     * Campi che qualcuno potrebbe voler inviare perché li conosce dall'API delle offerte: non sono
     * errori di ortografia ma tentativi di decidere stato, provenienza o importi. Il messaggio lo
     * dice, così chi legge il {@code 422} capisce che il dato non è sbagliato: è il server a
     * deciderlo.
     */
    private static final Map<String, String> SERVER_DECIDED_FIELDS = Map.of(
            "status", "Lo stato dell'offerta è deciso dal server e non può essere inviato",
            "source", "La provenienza dell'offerta è decisa dal server e non può essere inviata",
            "offerId", "L'identificativo dell'offerta lo assegna il server e non può essere inviato",
            "totalAmount", "Gli importi sono calcolati dal server e non possono essere inviati",
            "subtotal", "Gli importi sono calcolati dal server e non possono essere inviati");

    /** {@code offer.note} è {@code varchar(1000)}. */
    private static final int MAX_NOTE_LENGTH = 1000;

    /** {@code offer_line.note} è {@code varchar(500)}. */
    private static final int MAX_LINE_NOTE_LENGTH = 500;

    /** {@code offer_line.unit_price} è {@code numeric(19,4)}. */
    private static final int MAX_PRICE_DECIMALS = 4;

    private static final int MAX_PRICE_INTEGER_DIGITS = 15;

    /**
     * Traduce il corpo in valori tipizzati, aggiungendo i problemi trovati.
     *
     * @param body albero JSON del corpo: {@code null} o non oggetto è a sua volta un problema
     * @param problems lista in cui aggiungere i problemi: la passa il chiamante perché la stessa
     *     lista raccoglie anche i controlli di dominio
     * @return i valori letti; i campi problematici restano {@code null}
     */
    public IntakeOfferRequest parse(JsonNode body, List<ApiFieldError> problems) {
        if (body == null || !body.isObject()) {
            problems.add(new ApiFieldError("body",
                    "Il corpo deve essere un oggetto JSON con i campi del contratto di intake"));
            return new IntakeOfferRequest(null, null, null, null, null, List.of());
        }
        rejectUnexpectedFields(body, ALLOWED_FIELDS, "", problems);

        return new IntakeOfferRequest(
                requiredText(body.get("rfqNumber"), "rfqNumber", problems),
                requiredText(body.get("supplierVatNumber"), "supplierVatNumber", problems),
                requiredText(body.get("currency"), "currency", problems),
                date(body.get("validUntil"), problems),
                optionalText(body.get("note"), "note", MAX_NOTE_LENGTH, problems),
                lines(body.get("lines"), problems));
    }

    /**
     * Righe del documento. Elenco assente o vuoto è un problema: un'offerta senza righe non è
     * un'offerta, e il contratto richiede almeno una riga.
     */
    private List<IntakeOfferLine> lines(JsonNode node, List<ApiFieldError> problems) {
        if (node == null || node.isNull()) {
            problems.add(new ApiFieldError("lines",
                    "Almeno una riga è obbligatoria: il documento non ne dichiara"));
            return List.of();
        }
        if (!node.isArray()) {
            problems.add(new ApiFieldError("lines", "Le righe devono essere un elenco"));
            return List.of();
        }
        if (node.isEmpty()) {
            problems.add(new ApiFieldError("lines", "Almeno una riga è obbligatoria"));
            return List.of();
        }

        List<IntakeOfferLine> lines = new ArrayList<>();
        for (int index = 0; index < node.size(); index++) {
            String path = "lines[" + index + "]";
            JsonNode lineNode = node.get(index);
            if (lineNode == null || !lineNode.isObject()) {
                problems.add(new ApiFieldError(path, "La riga deve essere un oggetto JSON"));
                continue;
            }
            rejectUnexpectedFields(lineNode, ALLOWED_LINE_FIELDS, path, problems);
            lines.add(new IntakeOfferLine(
                    requiredText(lineNode.get("sku"), path + ".sku", problems),
                    price(lineNode.get("unitPrice"), path + ".unitPrice", problems),
                    leadTimeDays(lineNode.get("leadTimeDays"), path + ".leadTimeDays", problems),
                    optionalText(lineNode.get("note"), path + ".note", MAX_LINE_NOTE_LENGTH,
                            problems)));
        }
        return lines;
    }

    /**
     * Prezzo unitario: stringa o numero, al massimo quattro decimali significativi.
     *
     * <p>Il contratto lo esprime come stringa ({@code "12.5000"}) perché un numero JSON non ha
     * scala; un numero viene accettato lo stesso per non rifiutare un client che lo invia così.
     * Il confronto con zero è un controllo di dominio e vive nel service.</p>
     */
    private BigDecimal price(JsonNode node, String field, List<ApiFieldError> problems) {
        if (node == null || node.isNull()) {
            problems.add(new ApiFieldError(field, REQUIRED_MESSAGE));
            return null;
        }
        BigDecimal value;
        if (node.isNumber()) {
            value = node.decimalValue();
        } else if (node.isString()) {
            try {
                value = new BigDecimal(node.stringValue().trim());
            } catch (NumberFormatException exception) {
                problems.add(new ApiFieldError(field, "Prezzo unitario non numerico"));
                return null;
            }
        } else {
            problems.add(new ApiFieldError(field, "Prezzo unitario non numerico"));
            return null;
        }
        if (value.stripTrailingZeros().scale() > MAX_PRICE_DECIMALS) {
            problems.add(new ApiFieldError(field,
                    "Il prezzo unitario ammette al massimo " + MAX_PRICE_DECIMALS + " decimali"));
            return null;
        }
        if (value.precision() - value.scale() > MAX_PRICE_INTEGER_DIGITS) {
            problems.add(new ApiFieldError(field, "Il prezzo unitario ha troppe cifre intere"));
            return null;
        }
        return value;
    }

    /** Giorni di consegna: numero intero. Il segno è un controllo di dominio, qui basta il tipo. */
    private Integer leadTimeDays(JsonNode node, String field, List<ApiFieldError> problems) {
        if (node == null || node.isNull()) {
            problems.add(new ApiFieldError(field, REQUIRED_MESSAGE));
            return null;
        }
        if (!node.isIntegralNumber() || !node.canConvertToInt()) {
            problems.add(new ApiFieldError(field,
                    "I giorni di consegna devono essere un numero intero"));
            return null;
        }
        return node.intValue();
    }

    /** Data di validità in formato ISO ({@code yyyy-MM-dd}), come la legge il resto dell'API. */
    private LocalDate date(JsonNode node, List<ApiFieldError> problems) {
        String text = requiredText(node, "validUntil", problems);
        if (text == null) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException exception) {
            problems.add(new ApiFieldError("validUntil",
                    "Data di validità non valida: usare il formato ISO yyyy-MM-dd"));
            return null;
        }
    }




    /** Testo obbligatorio: assente, {@code null} o vuoto sono lo stesso problema. */
    private String requiredText(JsonNode node, String field, List<ApiFieldError> problems) {
        if (node == null || node.isNull()) {
            problems.add(new ApiFieldError(field, REQUIRED_MESSAGE));
            return null;
        }
        if (!node.isString()) {
            problems.add(new ApiFieldError(field, "Valore non testuale"));
            return null;
        }
        String value = node.stringValue().trim();
        if (value.isEmpty()) {
            problems.add(new ApiFieldError(field, REQUIRED_MESSAGE));
            return null;
        }
        return value;
    }

    /** Testo facoltativo: assente, {@code null} o vuoto diventano {@code null}. */
    private String optionalText(JsonNode node, String field, int maxLength,
                                List<ApiFieldError> problems) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            problems.add(new ApiFieldError(field, "Valore non testuale"));
            return null;
        }
        String value = node.stringValue().trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > maxLength) {
            problems.add(new ApiFieldError(field,
                    "Il testo non può superare " + maxLength + " caratteri"));
            return null;
        }
        return value;
    }

    /**
     * Rifiuta i campi che il contratto non prevede.
     *
     * <p>Un campo sconosciuto non viene ignorato in silenzio: il contratto è stretto e un nome che
     * non appartiene al contratto è quasi sempre il segno che il chiamante crede di poter decidere
     * qualcosa. Stato, provenienza, identificativi e importi hanno un messaggio proprio, perché
     * sono i casi che qualcuno prova davvero a inviare.</p>
     */
    private void rejectUnexpectedFields(JsonNode node, Set<String> allowed, String prefix,
                                        List<ApiFieldError> problems) {
        for (Map.Entry<String, JsonNode> property : node.properties()) {
            String name = property.getKey();
            if (allowed.contains(name)) {
                continue;
            }
            String field = prefix.isEmpty() ? name : prefix + "." + name;
            String reason = SERVER_DECIDED_FIELDS.get(name);
            problems.add(new ApiFieldError(field, reason == null
                    ? "Campo non ammesso dal contratto di intake"
                    : reason));
        }
    }
}
