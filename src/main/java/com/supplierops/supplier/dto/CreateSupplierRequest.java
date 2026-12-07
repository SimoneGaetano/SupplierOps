package com.supplierops.supplier.dto;

import com.supplierops.supplier.domain.VatNumber;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Creazione di un fornitore.
 *
 * <p>{@code name} e {@code vatNumber} sono obbligatori: la partita IVA è la chiave con cui il
 * fornitore viene cercato e non ha un default. {@code countryCode} è obbligatorio e in formato
 * ISO 3166-1 alpha-2. I campi facoltativi vuoti vengono salvati come {@code null} dal service,
 * così "" e "campo assente" producono lo stesso risultato.</p>
 *
 * @param name ragione sociale
 * @param vatNumber partita IVA; il service la normalizza (spazi rimossi, maiuscolo)
 * @param email recapito email facoltativo, validato se presente
 * @param phone telefono facoltativo
 * @param addressLine via e numero civico
 * @param city città
 * @param postalCode codice postale
 * @param countryCode codice paese di 2 lettere
 */
public record CreateSupplierRequest(
        @NotBlank(message = "Il nome è obbligatorio")
        @Size(max = 150, message = "Il nome non può superare 150 caratteri")
        String name,

        @NotBlank(message = "La partita IVA è obbligatoria")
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

        @NotBlank(message = "Il codice paese è obbligatorio")
        @Pattern(regexp = "[A-Za-z]{2}",
                message = "Il codice paese deve avere 2 lettere (ISO 3166-1 alpha-2)")
        String countryCode) {
}
