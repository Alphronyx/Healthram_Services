/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Root exception for the HealthRam platform.
 *
 * <p>Every domain exception must extend this class so that {@link GlobalExceptionHandler} can map
 * it to a typed {@code ApiResponse<Void>}. Never instantiate this class directly — use a typed
 * subclass (e.g. {@link PatientNotFoundException}).
 *
 * <p>The {@code errorCode} follows the convention defined in {@link
 * com.healthram.common.constant.ErrorCodes}: {@code HR{DOMAIN}{3-digits}}.
 */
@Getter
public class HealthRamException extends RuntimeException {

  /** Platform-specific error code for logging, monitoring, and client error pages. */
  private final String errorCode;

  /** HTTP status to use in the response. */
  private final HttpStatus httpStatus;

  public HealthRamException(String errorCode, String message, HttpStatus httpStatus) {
    super(message);
    this.errorCode = errorCode;
    this.httpStatus = httpStatus;
  }

  public HealthRamException(
      String errorCode, String message, HttpStatus httpStatus, Throwable cause) {
    super(message, cause);
    this.errorCode = errorCode;
    this.httpStatus = httpStatus;
  }
}
