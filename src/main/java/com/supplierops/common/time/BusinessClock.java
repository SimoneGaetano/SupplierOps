package com.supplierops.common.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * "Oggi" del dominio, calcolato nel fuso delle date di business configurato.
 *
 * <p>Le scadenze, le validità, l'anno dei numeri leggibili e la finestra predefinita dei KPI sono
 * date di calendario: non dipendono dall'istante ma dal giorno. Il giorno lo decide questa classe,
 * con il fuso indicato da {@code supplierops.business-zone} (default {@code UTC}), leggendo
 * l'orologio dell'applicazione ({@link Clock}). Gli istanti di audit restano invece UTC: il fuso
 * vale solo per le date di business.</p>
 *
 * <p>Il valore della proprietà è un identificatore di zona IANA (per esempio {@code Europe/Rome}).
 * Un valore sconosciuto ferma l'avvio con un messaggio esplicito, invece di ripiegare in silenzio
 * su UTC e spostare le scadenze di un giorno.</p>
 */
@Component
public class BusinessClock {

    private final Clock clock;
    private final ZoneId zone;

    public BusinessClock(Clock clock, @Value("${supplierops.business-zone:UTC}") String businessZone) {
        this.clock = clock;
        this.zone = parseZone(businessZone);
    }

    /** Data di calendario corrente nel fuso delle date di business. */
    public LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    /** Anno corrente nello stesso fuso: è la parte di anno dei numeri leggibili. */
    public int currentYear() {
        return today().getYear();
    }

    /** Fuso configurato: serve a chi deve spiegarlo o convertire una data di business. */
    public ZoneId zone() {
        return zone;
    }

    /** Orologio dell'applicazione, per gli istanti (audit, consegne, approvazioni). */
    public Clock clock() {
        return clock;
    }

    private static ZoneId parseZone(String businessZone) {
        if (businessZone == null || businessZone.isBlank()) {
            return ZoneId.of("UTC");
        }
        try {
            return ZoneId.of(businessZone.trim());
        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "supplierops.business-zone non valida: " + businessZone
                            + " (usare un identificatore IANA, per esempio Europe/Rome o UTC)",
                    exception);
        }
    }
}
