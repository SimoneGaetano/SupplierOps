package com.supplierops.catalog.dto;

import com.supplierops.catalog.domain.UnitOfMeasure;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Creazione di un articolo di catalogo.
 *
 * <p>Lo SKU è obbligatorio e unico: è la chiave con cui il buyer cerca l'articolo, quindi il
 * server non ne genera uno. L'unità di misura è obbligatoria e deve appartenere all'insieme
 * chiuso ammesso; il confronto è case-insensitive e il valore salvato è quello canonico.</p>
 *
 * @param sku codice articolo, unico
 * @param name nome leggibile
 * @param description descrizione facoltativa
 * @param unitOfMeasure unità di misura ammessa
 */
public record CreateProductRequest(
        @NotBlank(message = "Lo SKU è obbligatorio")
        @Size(max = 64, message = "Lo SKU non può superare 64 caratteri")
        String sku,

        @NotBlank(message = "Il nome è obbligatorio")
        @Size(max = 150, message = "Il nome non può superare 150 caratteri")
        String name,

        @Size(max = 1000, message = "La descrizione non può superare 1000 caratteri")
        String description,

        @NotBlank(message = "L'unità di misura è obbligatoria")
        @Pattern(regexp = UnitOfMeasure.INPUT_PATTERN,
                message = "Unità di misura non ammessa: usare PIECE, KG, LITRE, METRE, BOX o PACK")
        String unitOfMeasure) {
}
