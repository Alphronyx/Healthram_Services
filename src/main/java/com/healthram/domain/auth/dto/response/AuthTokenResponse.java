/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response returned by {@code POST /v1/auth/verify-otp} on successful authentication.
 *
 * @param token signed JWT (include as {@code Authorization: Bearer <token>} in every request)
 * @param patientId UUID of the authenticated patient
 * @param isNewPatient {@code true} if this is first-time login; client should navigate to profile
 *     setup
 * @param expiresInSeconds token TTL in seconds
 */
@Schema(description = "JWT token response after successful OTP verification")
public record AuthTokenResponse(
    @Schema(description = "JWT access token") String token,
    @Schema(description = "Patient UUID") String patientId,
    @Schema(description = "true if the patient has not yet completed profile setup")
        boolean isNewPatient,
    @Schema(description = "Token TTL in seconds", example = "604800") long expiresInSeconds) {}
