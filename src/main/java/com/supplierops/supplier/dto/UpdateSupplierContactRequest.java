package com.supplierops.supplier.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Modifica parziale di un contatto (PATCH).
 *
 * <p>Nome ed email non possono essere svuotati: sono obbligatori nel database. Per i campi
 * facoltativi la stringa vuota significa "svuota". {@code primaryContact = true} toglie il flag al
 * contatto primario precedente, {@code false} lascia il fornitore senza primario.</p>
 */
public record UpdateSupplierContactRequest(
        @Pattern(regexp = ".*\\S.*", message = "Il nome del contatto non può essere vuoto")
        @Size(max = 150, message = "Il nome del contatto non può superare 150 caratteri")
        String fullName,

        @Email(message = "L'email non è valida")
        @Pattern(regexp = ".*\\S.*", message = "L'email del contatto non può essere vuota")
        @Size(max = 320, message = "L'email non può superare 320 caratteri")
        String email,

        @Size(max = 40, message = "Il telefono non può superare 40 caratteri")
        String phone,

        @Size(max = 100, message = "Il ruolo non può superare 100 caratteri")
        String jobTitle,

        Boolean primaryContact) {

    @AssertTrue(message = "Specificare almeno un campo da modificare")
    public boolean isAtLeastOneFieldPresent() {
        return fullName != null || email != null || phone != null
                || jobTitle != null || primaryContact != null;
    }
}
