/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A one-time challenge for an app or website proof.
 *
 * @param challenge random text to bind the proof to; valid once
 * @param expiresAt when it stops being accepted
 */
public record AttestationChallengeResponse(
    @Schema(example = "q8Zr3nT1mA9xQwE5vL2kP7sY0dH4cB6uJ8fN1gR3tW5") String challenge,
    Instant expiresAt) {}
