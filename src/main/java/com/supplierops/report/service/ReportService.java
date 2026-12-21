package com.supplierops.report.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.time.BusinessClock;
import com.supplierops.incident.domain.IncidentType;
import com.supplierops.report.dto.SupplierReportDetailResponse;
import com.supplierops.report.dto.SupplierReportResponse;
import com.supplierops.report.repository.IncidentTypeCountProjection;
import com.supplierops.report.repository.ReportRepository;
import com.supplierops.report.repository.SupplierMetricsProjection;
import com.supplierops.report.repository.SupplierNameProjection;

/**
 * KPI per fornitore, calcolati a richiesta su una finestra di date.
 *
 * <p>La finestra è di calendario e si applica alla <strong>data di approvazione</strong> degli
 * ordini, letta in UTC: {@code from} e {@code to} sono inclusivi. Senza parametri vale l'ultimo
 * trimestre (novanta giorni, estremi compresi). Se arriva solo una delle due date, l'altra si ricava
 * dalla finestra predefinita; se {@code from} è successiva a {@code to} la richiesta è invalida.</p>
 *
 * <p>Il servizio non calcola niente a mano riga per riga: chiede aggregati al repository e applica
 * la sola regola del rapporto. Non esiste un punteggio complessivo né una classifica: le voci sono
 * ordinate per nome del fornitore, l'unico ordinamento ammesso.</p>
 */
@Service
public class ReportService {

    /** Ampiezza della finestra predefinita, in giorni inclusivi. */
    static final int DEFAULT_WINDOW_DAYS = 90;

    private final ReportRepository reportRepository;
    private final ReportMapper mapper;
    private final BusinessClock businessClock;

    public ReportService(ReportRepository reportRepository, ReportMapper mapper,
                         BusinessClock businessClock) {
        this.reportRepository = reportRepository;
        this.mapper = mapper;
        this.businessClock = businessClock;
    }

    /** Elenco paginato dei fornitori con almeno un ordine approvato nella finestra. */
    @Transactional(readOnly = true)
    public PageResponse<SupplierReportResponse> list(LocalDate from, LocalDate to, Pageable pageable) {
        Window window = window(from, to);
        Page<SupplierMetricsProjection> page = isAscending(pageable)
                ? reportRepository.findSupplierMetricsAscending(window.fromInstant(),
                        window.toExclusive(), withoutSort(pageable))
                : reportRepository.findSupplierMetricsDescending(window.fromInstant(),
                        window.toExclusive(), withoutSort(pageable));
        return PageResponse.of(page.map(mapper::toSummary));
    }

    /**
     * Toglie l'ordinamento dal {@link Pageable} prima di passarlo alla query.
     *
     * <p>La query è nativa e ha già il suo {@code order by s.name}: un ordinamento aggiunto dal
     * framework verrebbe tradotto in una colonna dell'entity ordine ({@code w.suppliername}),
     * inesistente. La direzione scelta dal client è già stata validata e viene applicata scegliendo
     * la query. L'ordinamento è solo per nome: nessun campo di metrica è ordinabile.</p>
     */
    private static Pageable withoutSort(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    }

    /** La direzione richiesta per {@code supplierName}; in assenza vale l'ordine crescente. */
    private static boolean isAscending(Pageable pageable) {
        Sort.Order order = pageable.getSort().getOrderFor("supplierName");
        return order == null || order.isAscending();
    }

    /**
     * Dettaglio di un fornitore: metriche e conteggi che le compongono.
     *
     * <p>Un fornitore inesistente risponde 404; un fornitore esistente senza ordini approvati nella
     * finestra risponde con metriche {@code null} e conteggi a zero, perché non è un errore ma
     * l'assenza di dati.</p>
     */
    @Transactional(readOnly = true)
    public SupplierReportDetailResponse get(UUID supplierId, LocalDate from, LocalDate to) {
        Window window = window(from, to);
        String id = supplierId.toString();
        SupplierNameProjection supplier = reportRepository.findSupplier(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fornitore non trovato"));
        List<SupplierMetricsProjection> rows = reportRepository.findSupplierMetricsFor(id,
                window.fromInstant(), window.toExclusive());
        SupplierMetricsProjection metrics = rows.isEmpty() ? null : rows.get(0);
        Map<IncidentType, Long> incidentsByType = incidentsByType(id, window);
        return new SupplierReportDetailResponse(supplier.getSupplierId(), supplier.getSupplierName(),
                window.from(), window.to(), mapper.toMetrics(metrics),
                mapper.toCounts(metrics, incidentsByType));
    }

    /**
     * Incidenti per tipo, con tutti i tipi presenti anche a zero: una chiave che compare e una che
     * sparisce renderebbero fragile il client e il confronto fra due finestre.
     */
    private Map<IncidentType, Long> incidentsByType(String supplierId, Window window) {
        Map<IncidentType, Long> counts = new EnumMap<>(IncidentType.class);
        for (IncidentType type : IncidentType.values()) {
            counts.put(type, 0L);
        }
        for (IncidentTypeCountProjection row : reportRepository.findIncidentsByType(supplierId,
                window.fromInstant(), window.toExclusive())) {
            counts.put(IncidentType.valueOf(row.getIncidentType()), row.getIncidentCount());
        }
        return counts;
    }

    /**
     * Risolve la finestra effettiva e la traduce in istanti UTC.
     *
     * <p>L'estremo superiore diventa la mezzanotte del giorno dopo, esclusa: così la data {@code to}
     * è inclusa per intero senza dover convertire il fuso di ogni riga nella query.</p>
     */
    private Window window(LocalDate from, LocalDate to) {
        // Il limite predefinito è il "today" del dominio, nel fuso delle date di business. La
        // conversione ai due istanti resta in UTC come prima: la finestra si applica a
        // approved_at, che è un istante, e il contratto del report non cambia.
        LocalDate today = businessClock.today();
        LocalDate resolvedTo = to == null ? today : to;
        LocalDate resolvedFrom =
                from == null ? resolvedTo.minusDays(DEFAULT_WINDOW_DAYS - 1L) : from;
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new InvalidRequestException("from",
                    "La data iniziale non può essere successiva alla data finale");
        }
        return new Window(resolvedFrom, resolvedTo,
                resolvedFrom.atStartOfDay(ZoneOffset.UTC).toInstant(),
                resolvedTo.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    /** Finestra di calendario risolta, con i due istanti UTC usati dalla query. */
    private record Window(LocalDate from, LocalDate to, Instant fromInstant, Instant toExclusive) {
    }
}
