package com.supplierops.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Traduzione degli errori di concorrenza e di integrità nei codici dedicati, senza database.
 *
 * <p>Il conflitto di versione vale per tutte le entità con {@code @Version} (richiesta di offerta,
 * offerta, ordine) e arriva all'handler come {@code OptimisticLockingFailureException}. La corsa fra
 * due creazioni dell'ordine della stessa offerta arriva come violazione del vincolo
 * {@code uq_purchase_order_offer}: PostgreSQL ne scrive il nome nel messaggio, ed è l'unico modo per
 * distinguerla da qualunque altra violazione di integrità, che resta un {@code conflict} generico.
 * La corsa vera è provata in {@code OrderConcurrencyApiTest}; qui si fissa la traduzione.</p>
 */
class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/v1/orders");
    }

    @Test
    void optimisticLockFailureUsesTheDedicatedVersionConflictCode() {
        ProblemDetail problem = handler.handleOptimisticLock(
                new OptimisticLockingFailureException(
                        "Row was updated or deleted by another transaction"),
                request);

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getProperties()).containsEntry("code", "version_conflict");
    }

    @Test
    void orderOfferUniqueViolationUsesOrderAlreadyExists() {
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "could not execute statement",
                new IllegalStateException("ERROR: duplicate key value violates unique constraint "
                        + "\"uq_purchase_order_offer\"\n  Detail: Key (offer_id)=(…) already exists."));

        ProblemDetail problem = handler.handleIntegrityViolation(exception, request);

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getProperties()).containsEntry("code", "order_already_exists");
    }

    @Test
    void otherIntegrityViolationsKeepTheGenericConflictCode() {
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "could not execute statement",
                new IllegalStateException("ERROR: new row for relation \"product\" violates check "
                        + "constraint \"ck_product_sku\""));

        ProblemDetail problem = handler.handleIntegrityViolation(exception, request);

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getProperties()).containsEntry("code", "conflict");
    }
}
