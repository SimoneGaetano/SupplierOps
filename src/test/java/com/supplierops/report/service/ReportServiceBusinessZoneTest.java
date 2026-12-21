package com.supplierops.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.supplierops.common.time.BusinessClock;
import com.supplierops.report.dto.SupplierReportDetailResponse;
import com.supplierops.report.repository.ReportRepository;
import com.supplierops.report.repository.SupplierNameProjection;

/**
 * La finestra predefinita dei KPI parte dal "today" del dominio, quindi sente il fuso di business.
 *
 * <p>Il repository è un mock e l'orologio è fissato: si osserva solo quale finestra il service
 * chiede davvero, senza database e senza ora reale.</p>
 */
class ReportServiceBusinessZoneTest {

    private static final Instant NEW_YEAR_EVE_LATE_EVENING = Instant.parse("2026-12-31T23:30:00Z");
    private static final Clock FIXED = Clock.fixed(NEW_YEAR_EVE_LATE_EVENING, ZoneOffset.UTC);

    private final UUID supplierId = UUID.randomUUID();

    @Test
    void defaultWindowEndsOnBusinessTodayNotOnTheUtcDay() {
        ReportRepository repository = repositoryWithSupplier();
        ReportService service = new ReportService(repository, new ReportMapper(),
                new BusinessClock(FIXED, "Pacific/Kiritimati"));

        SupplierReportDetailResponse detail = service.get(supplierId, null, null);

        // A Kiritimati (UTC+14) è già il 1° gennaio 2027; la finestra è di 90 giorni inclusivi.
        assertThat(detail.to()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(detail.from()).isEqualTo(LocalDate.of(2026, 10, 4));
        verify(repository).findSupplierMetricsFor(supplierId.toString(),
                LocalDate.of(2026, 10, 4).atStartOfDay(ZoneOffset.UTC).toInstant(),
                LocalDate.of(2027, 1, 2).atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    @Test
    void utcZoneKeepsTheUtcDayForTheSameInstant() {
        ReportRepository repository = repositoryWithSupplier();
        ReportService service = new ReportService(repository, new ReportMapper(),
                new BusinessClock(FIXED, "UTC"));

        SupplierReportDetailResponse detail = service.get(supplierId, null, null);

        assertThat(detail.to()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(detail.from()).isEqualTo(LocalDate.of(2026, 10, 3));
    }

    private ReportRepository repositoryWithSupplier() {
        ReportRepository repository = mock(ReportRepository.class);
        SupplierNameProjection supplier = mock(SupplierNameProjection.class);
        when(supplier.getSupplierId()).thenReturn(supplierId);
        when(supplier.getSupplierName()).thenReturn("Alfa Srl");
        when(repository.findSupplier(supplierId.toString())).thenReturn(Optional.of(supplier));
        when(repository.findSupplierMetricsFor(eq(supplierId.toString()), any(), any()))
                .thenReturn(List.of());
        when(repository.findIncidentsByType(eq(supplierId.toString()), any(), any()))
                .thenReturn(List.of());
        return repository;
    }
}
