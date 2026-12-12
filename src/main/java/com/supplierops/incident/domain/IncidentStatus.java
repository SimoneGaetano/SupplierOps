package com.supplierops.incident.domain;

/**
 * Ciclo di vita di una contestazione.
 *
 * <p>Tre soli stati: la contestazione si apre ({@code OPEN}) e si chiude, o perché è stata risolta
 * — la merce mancante è arrivata, il fornitore ha riconosciuto l'errore — o perché è stata
 * respinta. Entrambe le chiusure richiedono una nota, e da uno stato chiuso non si torna
 * indietro: riaprire significherebbe riscrivere una decisione già comunicata. Un problema nuovo è
 * un incidente nuovo, che resta nella storia con la sua data.</p>
 */
public enum IncidentStatus {

    /** Aperto: nessuno ha ancora deciso come finisce. */
    OPEN,

    /** Risolto con una nota: il problema è stato gestito. */
    RESOLVED,

    /** Respinto con una nota: la contestazione non è stata accolta. Terminale. */
    REJECTED;

    /**
     * Dice se il passaggio a {@code target} è ammesso.
     *
     * @param target stato di destinazione
     * @return {@code true} se la transizione è ammessa
     */
    public boolean canTransitionTo(IncidentStatus target) {
        return switch (this) {
            case OPEN -> target == RESOLVED || target == REJECTED;
            case RESOLVED, REJECTED -> false;
        };
    }
}
