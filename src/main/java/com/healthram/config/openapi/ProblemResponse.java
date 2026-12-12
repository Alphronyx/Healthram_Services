/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.openapi;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import com.healthram.common.exception.GlobalExceptionHandler;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Documentation-only model of the error body that every endpoint returns ({@code
 * application/problem+json}, RFC 9457). The body itself is built by {@link
 * com.healthram.common.response.ProblemDetailFactory}; this record only describes it in the OpenAPI
 * document, so keep the two in step.
 *
 * @param type {@code urn:healthram:error:<errorCode>}
 * @param title the error name
 * @param status the HTTP status
 * @param detail a localized, human-readable explanation; never parse it
 * @param instance the request path
 * @param errorCode the stable error code; clients branch on this
 * @param timestamp when the error occurred
 * @param traceId the distributed-trace id, when tracing is active; quote it to support
 * @param violations the invalid fields, for {@code HRGEN001} only
 */
@Schema(name = "Problem", description = "Error response (RFC 9457 problem details)")
public record ProblemResponse(
    @Schema(example = "urn:healthram:error:HRAUTH001") URI type,
    @Schema(example = "INVALID_OTP") String title,
    @Schema(example = "401") int status,
    @Schema(example = "The OTP you entered is incorrect. 2 attempt(s) remaining.") String detail,
    @Schema(example = "/healthram/api/v1/auth/patient/otp/verify") URI instance,
    @Schema(
            example = "HRAUTH001",
            requiredMode = Schema.RequiredMode.REQUIRED,
            description = "Stable error code. Clients must branch on this, never on detail.")
        String errorCode,
    Instant timestamp,
    @Schema(example = "6f1c2a9e8b7d4c3a") String traceId,
    List<GlobalExceptionHandler.Violation> violations) {}
