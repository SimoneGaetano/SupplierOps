package com.supplierops.catalog.dto;

import com.supplierops.catalog.domain.UnitOfMeasure;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Modifica parziale di un articolo di catalogo (PATCH).
 *
 * <p>Ogni campo assente resta invariato, almeno uno deve essere presente. SKU e nome non possono
 * essere svuotati; per la descrizione facoltativa la stringa vuota significa "cancella il testo".
 * {@code active=false} disattiva l'articolo: resta leggibile e referenziabile dallo storico.</p>
 */
public record UpdateProductRequest(
        @Pattern(regexp = ".*\\S.*", message = "Lo SKU non può essere vuoto")
        @Size(max = 64, message = "Lo SKU non può superare 64 caratteri")
        String sku,

        @Pattern(regexp = ".*\\S.*", message = "Il nome non può essere vuoto")
        @Size(max = 150, message = "Il nome non può superare 150 caratteri")
        String name,

        @Size(max = 1000, message = "La descrizione non può superare 1000 caratteri")
        String description,

        @Pattern(regexp = UnitOfMeasure.INPUT_PATTERN,
                message = "Unità di misura non ammessa: usare PIECE, KG, LITRE, METRE, BOX o PACK")
        String unitOfMeasure,

        Boolean active) {

    @AssertTrue(message = "Specificare almeno un campo da modificare")
    public boolean isAtLeastOneFieldPresent() {
        return sku != null || name != null || description != null
                || unitOfMeasure != null || active != null;
    }
}
