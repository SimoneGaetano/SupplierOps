package com.supplierops.common.error;

import java.net.URI;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Unico punto di traduzione delle eccezioni in {@code ProblemDetail}.
 *
 * <p>Copre gli errori applicativi ({@link ApiException}), la validazione degli input e gli errori
 * generici del framework. I 401/403 prodotti dai filtri di sicurezza <strong>non</strong> passano
 * da qui: sono gestiti da {@code JsonAuthenticationEntryPoint} e {@code JsonAccessDeniedHandler},
 * ma usano le stesse funzioni di {@link ApiProblems} per mantenere il formato.</p>
 *
 * <p>Il messaggio di un errore 500 non contiene dettagli interni: lo stack trace va solo nei log.</p>
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /**
     * Nome del vincolo che rende unico l'ordine di un'offerta. PostgreSQL riporta il nome del
     * vincolo violato nel messaggio dell'errore: è l'unico modo per distinguere, in questo punto
     * unico di traduzione, la corsa fra due creazioni dello stesso ordine da qualunque altra
     * violazione di integrità.
     */
    static final String ORDER_OFFER_CONSTRAINT = "uq_purchase_order_offer";

    @ExceptionHandler(ApiException.class)
    ProblemDetail handleApiException(ApiException exception, HttpServletRequest request) {
        ProblemDetail problem = ApiProblems.create(exception.getStatus(), exception.getCode(),
                exception.getMessage(), instance(request));
        return ApiProblems.withErrors(problem, exception.getErrors());
    }

    /**
     * Rate limit superato su un endpoint che non ha un filtro davanti (l'assistente): stesso
     * {@code ProblemDetail} con {@code 429} e codice {@code too_many_attempts}, più l'header
     * {@code Retry-After} in secondi come lo scrivono i filtri di login e intake. Il ritorno è un
     * {@link ResponseEntity} perché l'header non fa parte del corpo del problema.
     */
    @ExceptionHandler(TooManyAttemptsException.class)
    ResponseEntity<ProblemDetail> handleTooManyAttempts(TooManyAttemptsException exception,
                                                         HttpServletRequest request) {
        ProblemDetail problem = ApiProblems.create(exception.getStatus(), exception.getCode(),
                exception.getMessage(), instance(request));
        return ResponseEntity.status(exception.getStatus())
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.retryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleInvalidBody(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ApiFieldError> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiFieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        ProblemDetail problem = ApiProblems.create(HttpStatus.BAD_REQUEST, ApiErrorCode.VALIDATION_FAILED,
                "Richiesta non valida", instance(request));
        return ApiProblems.withErrors(problem, errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ProblemDetail handleInvalidParameters(HandlerMethodValidationException exception, HttpServletRequest request) {
        List<ApiFieldError> errors = exception.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new ApiFieldError(result.getMethodParameter().getParameterName(),
                                error.getDefaultMessage())))
                .toList();
        ProblemDetail problem = ApiProblems.create(HttpStatus.BAD_REQUEST, ApiErrorCode.VALIDATION_FAILED,
                "Parametri non validi", instance(request));
        return ApiProblems.withErrors(problem, errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        ProblemDetail problem = ApiProblems.create(HttpStatus.BAD_REQUEST, ApiErrorCode.VALIDATION_FAILED,
                "Richiesta non valida", instance(request));
        return ApiProblems.withErrors(problem,
                List.of(new ApiFieldError(exception.getName(), "Valore non valido")));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ProblemDetail handleMissingParameter(MissingServletRequestParameterException exception,
                                         HttpServletRequest request) {
        ProblemDetail problem = ApiProblems.create(HttpStatus.BAD_REQUEST, ApiErrorCode.VALIDATION_FAILED,
                "Richiesta non valida", instance(request));
        return ApiProblems.withErrors(problem,
                List.of(new ApiFieldError(exception.getParameterName(), "Parametro obbligatorio")));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadableBody(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return ApiProblems.create(HttpStatus.BAD_REQUEST, ApiErrorCode.MALFORMED_REQUEST,
                "Corpo della richiesta assente o non leggibile", instance(request));
    }

    /**
     * File multipart più grande del limite di Spring: la richiesta viene fermata mentre viene
     * letta. Senza questo gestore l'eccezione finirebbe nel 500 generico; qui diventa un
     * {@code ProblemDetail} con {@code 413} e un codice stabile che il client sa leggere.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail handleUploadTooLarge(MaxUploadSizeExceededException exception,
                                       HttpServletRequest request) {
        return ApiProblems.create(HttpStatus.PAYLOAD_TOO_LARGE, ApiErrorCode.PAYLOAD_TOO_LARGE,
                "Il file caricato supera il limite consentito", instance(request));
    }

    /**
     * Richiesta multipart assente o malformata su un endpoint che legge un file: è un errore di
     * formato della richiesta, non un errore interno.
     */
    @ExceptionHandler(MultipartException.class)
    ProblemDetail handleMultipart(MultipartException exception, HttpServletRequest request) {
        return ApiProblems.create(HttpStatus.BAD_REQUEST, ApiErrorCode.VALIDATION_FAILED,
                "Richiesta multipart non valida", instance(request));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ProblemDetail handleNoResource(NoResourceFoundException exception, HttpServletRequest request) {
        return ApiProblems.create(HttpStatus.NOT_FOUND, ApiErrorCode.NOT_FOUND,
                "Risorsa non trovata", instance(request));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ProblemDetail handleMethodNotSupported(HttpRequestMethodNotSupportedException exception,
                                           HttpServletRequest request) {
        return ApiProblems.create(HttpStatus.METHOD_NOT_ALLOWED, ApiErrorCode.METHOD_NOT_ALLOWED,
                "Metodo HTTP non supportato", instance(request));
    }

    /**
     * Content-Type non gestito: un endpoint che legge JSON non deve accettare, per esempio,
     * {@code text/plain}. La risposta resta nel formato uniforme, con un codice stabile.
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ProblemDetail handleUnsupportedMediaType(HttpMediaTypeNotSupportedException exception,
                                             HttpServletRequest request) {
        return ApiProblems.create(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ApiErrorCode.UNSUPPORTED_MEDIA_TYPE,
                "Content-Type non supportato: usare application/json", instance(request));
    }

    /**
     * Violazione di un vincolo del database non intercettata prima nel service (es. due creazioni
     * concorrenti con la stessa email): il vincolo unico è l'ultima difesa, la risposta resta un 409.
     *
     * <p>La corsa fra due creazioni dell'ordine della stessa offerta ha già un codice proprio
     * ({@code order_already_exists}), usato dal controllo del service: se due richieste superano
     * insieme quel controllo, il vincolo {@code uq_purchase_order_offer} è l'ultima difesa e la
     * risposta non deve tornare un {@code conflict} generico. Il nome del vincolo arriva dal
     * messaggio di PostgreSQL; se il messaggio non lo contiene, resta il codice generico.</p>
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleIntegrityViolation(DataIntegrityViolationException exception, HttpServletRequest request) {
        String cause = exception.getMostSpecificCause().getMessage();
        LOGGER.warn("Violazione di integrità non gestita nel service: {}", cause);
        if (cause != null && cause.contains(ORDER_OFFER_CONSTRAINT)) {
            return ApiProblems.create(HttpStatus.CONFLICT, ApiErrorCode.ORDER_ALREADY_EXISTS,
                    "L'offerta ha già un ordine", instance(request));
        }
        return ApiProblems.create(HttpStatus.CONFLICT, ApiErrorCode.CONFLICT,
                "La richiesta viola un vincolo di integrità", instance(request));
    }

    /**
     * Conflitto di locking ottimistico: due operazioni hanno modificato lo stesso documento quasi
     * insieme e la seconda arriva su una versione già superata.
     *
     * <p>È il caso della selezione dell'offerta e delle transizioni dell'ordine: la prima
     * operazione vince, la seconda riceve un 409 con codice {@code version_conflict}, distinto dal
     * {@code conflict} generico dei vincoli di integrità. Il client capisce che il documento è
     * cambiato e che l'azione va riletta, non che la richiesta fosse malformata.</p>
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail handleOptimisticLock(OptimisticLockingFailureException exception,
                                       HttpServletRequest request) {
        LOGGER.warn("Conflitto di versione su {} {}: {}",
                request.getMethod(), request.getRequestURI(), exception.getMessage());
        return ApiProblems.create(HttpStatus.CONFLICT, ApiErrorCode.VERSION_CONFLICT,
                "Il documento è stato modificato da un'altra operazione", instance(request));
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) {
        LOGGER.error("Errore non gestito su {} {}", request.getMethod(), request.getRequestURI(), exception);
        return ApiProblems.create(HttpStatus.INTERNAL_SERVER_ERROR, ApiErrorCode.INTERNAL_ERROR,
                "Errore interno", instance(request));
    }

    private static URI instance(HttpServletRequest request) {
        return URI.create(request.getRequestURI());
    }
}

