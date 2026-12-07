package com.supplierops.supplier.dto;

import com.supplierops.supplier.domain.VatNumber;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Modifica parziale di un fornitore (PATCH).
 *
 * <p>Ogni campo assente resta invariato; almeno uno deve essere presente. Non è possibile
 * distinguere "campo assente" da "campo da svuotare" con {@code null}: per svuotare un campo
 * facoltativo si invia la stringa vuota, che il service traduce in {@code null}.</p>
 *
 * <p>La partita IVA è modificabile (un refuso in anagrafica non deve obbligare a creare un nuovo
 * fornitore) e viene rinormalizzata, con il controllo di unicità che esclude il fornitore stesso.</p>
 *
 * @param name nuova ragione sociale
 * @param vatNumber nuova partita IVA
 * @param email nuovo recapito email
 * @param phone nuovo telefono
 * @param addressLine nuovo indirizzo
 * @param city nuova città
 * @param postalCode nuovo codice postale
 * @param countryCode nuovo codice paese
 * @param active {@code false} disattiva, {@code true} riattiva
 */
public record UpdateSupplierRequest(
        @Pattern(regexp = ".*\\S.*", message = "Il nome non può essere vuoto")
        @Size(max = 150, message = "Il nome non può superare 150 caratteri")
        String name,

        @Pattern(regexp = VatNumber.INPUT_PATTERN,
                message = "La partita IVA deve contenere da 4 a 40 caratteri tra lettere, cifre e spazi")
        String vatNumber,

        @Email(message = "L'email non è valida")
        @Size(max = 320, message = "L'email non può superare 320 caratteri")
        String email,

        @Size(max = 40, message = "Il telefono non può superare 40 caratteri")
        String phone,

        @Size(max = 200, message = "L'indirizzo non può superare 200 caratteri")
        String addressLine,

        @Size(max = 100, message = "La città non può superare 100 caratteri")
        String city,

        @Size(max = 20, message = "Il codice postale non può superare 20 caratteri")
        String postalCode,

        @Pattern(regexp = "[A-Za-z]{2}",
                message = "Il codice paese deve avere 2 lettere (ISO 3166-1 alpha-2)")
        String countryCode,

        Boolean active) {

    @AssertTrue(message = "Specificare almeno un campo da modificare")
    public boolean isAtLeastOneFieldPresent() {
        return name != null || vatNumber != null || email != null || phone != null
                || addressLine != null || city != null || postalCode != null
                || countryCode != null || active != null;
    }
}
