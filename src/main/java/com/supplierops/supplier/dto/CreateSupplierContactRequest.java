package com.supplierops.supplier.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Creazione di un contatto annidato sotto un fornitore.
 *
 * <p>Nome ed email sono obbligatori: un contatto senza recapito non serve a nulla. Il flag
 * {@code primaryContact} è facoltativo e vale {@code false} se assente: il primo contatto non
 * diventa primario da solo, perché un primario implicito è una sorpresa difficile da correggere a
 * posteriori. Se {@code true}, il service toglie il flag a quello precedente.</p>
 *
 * @param fullName nome e cognome del referente
 * @param email recapito email
 * @param phone telefono facoltativo
 * @param jobTitle ruolo aziendale facoltativo
 * @param primaryContact {@code true} per renderlo il contatto primario del fornitore
 */
public record CreateSupplierContactRequest(
        @NotBlank(message = "Il nome del contatto è obbligatorio")
        @Size(max = 150, message = "Il nome del contatto non può superare 150 caratteri")
        String fullName,

        @NotBlank(message = "L'email del contatto è obbligatoria")
        @Email(message = "L'email non è valida")
        @Size(max = 320, message = "L'email non può superare 320 caratteri")
        String email,

        @Size(max = 40, message = "Il telefono non può superare 40 caratteri")
        String phone,

        @Size(max = 100, message = "Il ruolo non può superare 100 caratteri")
        String jobTitle,

        Boolean primaryContact) {
}
