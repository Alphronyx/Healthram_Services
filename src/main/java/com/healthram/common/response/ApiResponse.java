/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.response;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Standard API response envelope for all HealthRam REST endpoints.
 *
 * <p>Every controller must return {@code ResponseEntity<ApiResponse<T>>}. The {@code data} field is
 * omitted from JSON when null (error responses).
 *
 * <p>Example success response:
 *
 * <pre>{@code
 * {
 *   "errorCode": "HR_SUCCESS",
 *   "httpStatusCode": 200,
 *   "message": "Patient retrieved successfully",
 *   "data": { ... },
 *   "timestamp": "2026-10-18T14:35:22.000Z"
 * }
 * }</pre>
 *
 * @param <T> type of the {@code data} payload
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
    String errorCode, Integer httpStatusCode, String message, T data, String timestamp) {

  /** Convenience constructor – timestamp is generated automatically. */
  public ApiResponse(String errorCode, Integer httpStatusCode, String message, T data) {
    this(errorCode, httpStatusCode, message, data, Instant.now().toString());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // Static factory methods
  // ─────────────────────────────────────────────────────────────────────────

  /** HTTP 200 success. */
  public static <T> ApiResponse<T> success(
      String errorCode, Integer httpStatusCode, String message, T data) {
    return new ApiResponse<>(errorCode, httpStatusCode, message, data);
  }

  /** HTTP 200 success with default code. */
  public static <T> ApiResponse<T> ok(String message, T data) {
    return new ApiResponse<>("HR_SUCCESS", 200, message, data);
  }

  /** HTTP 201 created. */
  public static <T> ApiResponse<T> created(String message, T data) {
    return new ApiResponse<>("HR_SUCCESS", 201, message, data);
  }

  /** Error response – {@code data} is always null. */
  public static <T> ApiResponse<T> error(Integer httpStatusCode, String errorCode, String message) {
    return new ApiResponse<>(errorCode, httpStatusCode, message, null);
  }
}
