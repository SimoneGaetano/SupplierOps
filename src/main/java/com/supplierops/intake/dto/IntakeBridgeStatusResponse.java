package com.supplierops.intake.dto;

/**
 * Stato del ponte verso n8n, letto dalla sezione «Intake da PDF».
 *
 * <p>Espone solo un booleano: se il ponte è acceso o spento. L'indirizzo del webhook e la chiave
 * dell'endpoint restano sul server; il browser non li vede mai e non può ricavarli da questa
 * risposta.</p>
 *
 * @param enabled {@code true} se il webhook n8n è configurato e il ponte può inoltrare documenti
 */
public record IntakeBridgeStatusResponse(boolean enabled) {
}
