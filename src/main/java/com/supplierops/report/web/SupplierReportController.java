package com.supplierops.report.web;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.supplierops.common.pagination.PageRequests;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.report.dto.SupplierReportDetailResponse;
import com.supplierops.report.dto.SupplierReportResponse;
import com.supplierops.report.service.ReportService;

import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Report dei KPI per fornitore, in sola lettura.
 *
 * <p>Due sole rotte {@code GET}: l'elenco paginato e il dettaglio di un fornitore. Non esiste alcuna
 * scrittura, quindi il modulo non espone {@code POST}, {@code PUT}, {@code PATCH} o {@code DELETE};
 * la lettura è consentita a tutti i ruoli autenticati.</p>
 *
 * <p>{@code sort} accetta soltanto {@code supplierName}: ordinare per una metrica introdurrebbe un
 * ranking implicito, che è esattamente ciò che il report non deve fare. {@code from} e {@code to}
 * sono date ISO-8601 ({@code 2026-01-31}) e, se assenti, valgono gli ultimi novanta giorni.</p>
 */
@RestController
@RequestMapping("/api/v1/reports/suppliers")
@Tag(name = "KPI e report", description = "Quattro metriche per fornitore con numeratore e denominatore, in sola lettura")
public class SupplierReportController {

    /** Unico campo ordinabile: il nome del fornitore. */
    private static final Set<String> SORTABLE_PROPERTIES = Set.of("supplierName");

    private static final String DEFAULT_SORT = "supplierName,asc";

    private final ReportService reportService;

    public SupplierReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    PageResponse<SupplierReportResponse> list(@RequestParam(required = false) LocalDate from,
                                              @RequestParam(required = false) LocalDate to,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size,
                                              @RequestParam(required = false) String sort) {
        return reportService.list(from, to,
                PageRequests.from(page, size, sort, DEFAULT_SORT, SORTABLE_PROPERTIES));
    }

    @GetMapping("/{id}")
    SupplierReportDetailResponse get(@PathVariable UUID id,
                                     @RequestParam(required = false) LocalDate from,
                                     @RequestParam(required = false) LocalDate to) {
        return reportService.get(id, from, to);
    }
}
