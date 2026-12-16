/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.NonNull;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.healthram.common.response.ProblemDetailFactory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Translates exceptions raised by controllers into RFC 9457 problem details.
 *
 * <p>Rules:
 *
 * <ul>
 *   <li>{@link HealthRamException} – reported with its {@link ErrorCode}; {@link
 *       RateLimitExceededException} adds a {@code Retry-After} header.
 *   <li>Validation failures – 400 with a {@code violations} list of {@code field}/{@code message}.
 *   <li>Spring Security exceptions thrown by method security – 401/403, so they are not swallowed
 *       by the catch-all handler.
 *   <li>Anything else – logged with its stack trace and reported as a generic 500. No internal
 *       detail (class names, SQL, stack traces) ever reaches the client.
 * </ul>
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private final ProblemDetailFactory problemDetailFactory;

  /**
   * Handles HealthRam business exceptions.
   *
   * @param ex the exception
   * @param request the current request
   * @return the problem-detail response
   */
  @ExceptionHandler(HealthRamException.class)
  public ResponseEntity<ProblemDetail> handleHealthRam(
      HealthRamException ex, HttpServletRequest request) {
    var errorCode = ex.getErrorCode();
    if (errorCode.status().is5xxServerError() && ex.getCause() != null) {
      log.error("Request failed: errorCode={}, reason={}", errorCode, ex.getMessage(), ex);
    } else if (errorCode.status().is5xxServerError()) {
      // A known failure (vendor down, circuit open), already explained where it happened: the
      // stack trace adds only noise.
      log.error("Request failed: errorCode={}, reason={}", errorCode, ex.getMessage());
    } else {
      log.debug("Request rejected: errorCode={}, reason={}", errorCode, ex.getMessage());
    }
    var problem =
        problemDetailFactory.create(
            errorCode, request.getRequestURI(), request.getLocale(), ex.getMessageArgs());
    ex.getDetails().forEach(problem::setProperty);
    var response = ResponseEntity.status(errorCode.status());
    if (ex instanceof RateLimitExceededException rateLimited) {
      response.header(HttpHeaders.RETRY_AFTER, String.valueOf(rateLimited.retryAfterSeconds()));
      // Also in the body, for clients (and browsers, cross-origin) that do not read headers.
      problem.setProperty("retryAfterSeconds", rateLimited.retryAfterSeconds());
    }
    return response.body(problem);
  }

  /**
   * Handles constraint violations on validated method parameters (for example path variables).
   *
   * @param ex the exception
   * @param request the current request
   * @return a 400 problem-detail response listing each violation
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ProblemDetail> handleConstraintViolation(
      ConstraintViolationException ex, HttpServletRequest request) {
    var violations =
        ex.getConstraintViolations().stream()
            .map(v -> new Violation(v.getPropertyPath().toString(), v.getMessage()))
            .sorted(Comparator.comparing(Violation::field))
            .toList();
    return validationProblem(violations, request.getRequestURI(), request.getLocale());
  }

  /**
   * Handles method-security denials so they become 403 instead of 500.
   *
   * @param ex the exception
   * @param request the current request
   * @return a 403 problem-detail response
   */
  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ProblemDetail> handleAccessDenied(
      AccessDeniedException ex, HttpServletRequest request) {
    return problem(ErrorCode.ACCESS_DENIED, request);
  }

  /**
   * Handles authentication failures raised inside controllers.
   *
   * @param ex the exception
   * @param request the current request
   * @return a 401 problem-detail response
   */
  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ProblemDetail> handleAuthentication(
      AuthenticationException ex, HttpServletRequest request) {
    return problem(ErrorCode.AUTHENTICATION_REQUIRED, request);
  }

  /**
   * Last-resort handler. Logs the failure and returns a generic 500.
   *
   * @param ex the exception
   * @param request the current request
   * @return a 500 problem-detail response without internal details
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
    log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);
    return problem(ErrorCode.INTERNAL_ERROR, request);
  }

  /** {@inheritDoc} Reports each invalid field in a {@code violations} list. */
  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      @NonNull MethodArgumentNotValidException ex,
      @NonNull HttpHeaders headers,
      @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {
    var violations =
        ex.getBindingResult().getFieldErrors().stream()
            .map(error -> new Violation(error.getField(), error.getDefaultMessage()))
            .sorted(Comparator.comparing(Violation::field))
            .toList();
    var response = validationProblem(violations, pathOf(request), request.getLocale());
    return ResponseEntity.status(response.getStatusCode()).body(response.getBody());
  }

  /** {@inheritDoc} Reports unreadable or missing request bodies without parser details. */
  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      @NonNull HttpMessageNotReadableException ex,
      @NonNull HttpHeaders headers,
      @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {
    var problem =
        problemDetailFactory.create(
            ErrorCode.MALFORMED_REQUEST, pathOf(request), request.getLocale());
    return ResponseEntity.status(ErrorCode.MALFORMED_REQUEST.status()).body(problem);
  }

  private ResponseEntity<ProblemDetail> validationProblem(
      List<Violation> violations, String path, Locale locale) {
    var problem = problemDetailFactory.create(ErrorCode.VALIDATION_FAILED, path, locale);
    problem.setProperty("violations", violations);
    return ResponseEntity.status(ErrorCode.VALIDATION_FAILED.status()).body(problem);
  }

  private ResponseEntity<ProblemDetail> problem(ErrorCode errorCode, HttpServletRequest request) {
    return ResponseEntity.status(errorCode.status())
        .body(problemDetailFactory.create(errorCode, request.getRequestURI(), request.getLocale()));
  }

  private static String pathOf(WebRequest request) {
    return request instanceof ServletWebRequest servletRequest
        ? servletRequest.getRequest().getRequestURI()
        : null;
  }

  /**
   * One invalid input value.
   *
   * @param field the field or parameter path
   * @param message the validation message
   */
  public record Violation(String field, String message) {}
}
