/**
 * Gestione uniforme degli errori: un unico {@code @RestControllerAdvice} traduce le eccezioni
 * in RFC 9457 {@code ProblemDetail} con i campi aggiuntivi {@code code} ed {@code errors[]}.
 */
package com.supplierops.common.error;
