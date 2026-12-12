/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.response;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;

import org.slf4j.MDC;
import org.springframework.context.MessageSource;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import com.healthram.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * Builds RFC 9457 problem details for every error response, so that controller errors and
 * security-filter errors (401/403) share one format.
 *
 * <p>Each problem detail contains:
 *
 * <ul>
 *   <li>{@code type} – {@code urn:healthram:error:<code>};
 *   <li>{@code title} – the error code name, for example {@code INVALID_OTP};
 *   <li>{@code status} and a localized {@code detail};
 *   <li>{@code instance} – the request path;
 *   <li>{@code errorCode}, {@code timestamp} and, when tracing is active, {@code traceId}.
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class ProblemDetailFactory {

  private static final String TYPE_PREFIX = "urn:healthram:error:";

  private final MessageSource messageSource;

  /**
   * Creates a problem detail for an error.
   *
   * @param errorCode the error to report
   * @param requestPath the request path, used as {@code instance}; may be {@code null}
   * @param locale the locale for the {@code detail} message
   * @param messageArgs arguments for the localized message
   * @return a new problem detail
   */
  public ProblemDetail create(
      ErrorCode errorCode, String requestPath, Locale locale, Object... messageArgs) {
    var detail =
        messageSource.getMessage(errorCode.messageKey(), messageArgs, errorCode.name(), locale);
    var problem = ProblemDetail.forStatusAndDetail(errorCode.status(), detail);
    problem.setType(URI.create(TYPE_PREFIX + errorCode.code()));
    problem.setTitle(errorCode.name());
    if (requestPath != null) {
      problem.setInstance(URI.create(requestPath));
    }
    problem.setProperty("errorCode", errorCode.code());
    problem.setProperty("timestamp", Instant.now());
    var traceId = MDC.get("traceId");
    if (traceId != null) {
      problem.setProperty("traceId", traceId);
    }
    return problem;
  }
}
