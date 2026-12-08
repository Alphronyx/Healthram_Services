/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.response.ApiResponse;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Central exception handler for all HealthRam REST endpoints.
 *
 * <p>Maps every thrown exception to an {@link ApiResponse}{@code <Void>} so the client always
 * receives a structured JSON response with {@code errorCode}, {@code httpStatusCode}, and
 * {@code message}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  // ─────────────────────────────────────────────────────────────────────────
  // HealthRam domain exceptions
  // ─────────────────────────────────────────────────────────────────────────

  @ExceptionHandler(HealthRamException.class)
  public ResponseEntity<ApiResponse<Void>> handleHealthRamException(HealthRamException ex) {
    log.error(
        "HealthRam exception: errorCode={}, status={}, message={}",
        ex.getErrorCode(),
        ex.getHttpStatus(),
        ex.getMessage());
    return ResponseEntity.status(ex.getHttpStatus())
        .body(ApiResponse.error(ex.getHttpStatus().value(), ex.getErrorCode(), ex.getMessage()));
  }

  // ─────────────────────────────────────────────────────────────────────────
  // Spring Security
  // ─────────────────────────────────────────────────────────────────────────

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ApiResponse<Void>> handleAuthenticationException(
      AuthenticationException ex) {
    log.warn("Authentication failure: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(
            ApiResponse.error(
                HttpStatus.UNAUTHORIZED.value(), ErrorCodes.HRAUTH003, ex.getMessage()));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(AccessDeniedException ex) {
    log.warn("Access denied: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(
            ApiResponse.error(
                HttpStatus.FORBIDDEN.value(),
                ErrorCodes.HRAUTH004,
                "You do not have permission to perform this action"));
  }

  // ─────────────────────────────────────────────────────────────────────────
  // Validation
  // ─────────────────────────────────────────────────────────────────────────

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiResponse<Void>> handleValidationException(
      MethodArgumentNotValidException ex) {
    var message =
        ex.getBindingResult().getFieldErrors().stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.joining("; "));
    log.warn("Validation failed: {}", message);
    return ResponseEntity.badRequest()
        .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), ErrorCodes.HRGEN001, message));
  }

  @ExceptionHandler(MissingServletRequestParameterException.class)
  public ResponseEntity<ApiResponse<Void>> handleMissingParam(
      MissingServletRequestParameterException ex) {
    var message = "Required parameter '" + ex.getParameterName() + "' is missing";
    return ResponseEntity.badRequest()
        .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), ErrorCodes.HRGEN001, message));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(
      MethodArgumentTypeMismatchException ex) {
    var message = "Invalid value '" + ex.getValue() + "' for parameter '" + ex.getName() + "'";
    return ResponseEntity.badRequest()
        .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), ErrorCodes.HRGEN001, message));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiResponse<Void>> handleUnreadableMessage(
      HttpMessageNotReadableException ex) {
    return ResponseEntity.badRequest()
        .body(
            ApiResponse.error(
                HttpStatus.BAD_REQUEST.value(),
                ErrorCodes.HRGEN001,
                "Request body is missing or malformed"));
  }

  // ─────────────────────────────────────────────────────────────────────────
  // Database
  // ─────────────────────────────────────────────────────────────────────────

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(
      DataIntegrityViolationException ex) {
    log.error("Data integrity violation: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(
            ApiResponse.error(
                HttpStatus.CONFLICT.value(),
                ErrorCodes.HRGEN003,
                "A record with the same unique value already exists"));
  }

  // ─────────────────────────────────────────────────────────────────────────
  // File upload
  // ─────────────────────────────────────────────────────────────────────────

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ApiResponse<Void>> handleMaxUploadSize(
      MaxUploadSizeExceededException ex) {
    return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
        .body(
            ApiResponse.error(
                HttpStatus.PAYLOAD_TOO_LARGE.value(),
                ErrorCodes.HRGEN004,
                "File size exceeds the maximum allowed limit of 10 MB"));
  }

  // ─────────────────────────────────────────────────────────────────────────
  // Catch-all
  // ─────────────────────────────────────────────────────────────────────────

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Void>> handleGenericException(Exception ex) {
    log.error("Unexpected error", ex);
    return ResponseEntity.internalServerError()
        .body(
            ApiResponse.error(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                ErrorCodes.HRGEN002,
                "An unexpected error occurred. Please try again later."));
  }
}
