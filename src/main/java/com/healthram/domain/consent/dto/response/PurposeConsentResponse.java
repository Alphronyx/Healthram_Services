/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One purpose on Account &gt; Privacy and my data: its wording and the patient's current decision.
 *
 * @param option the purpose and its latest wording; send {@code option.textId} back when turning it
 *     on
 * @param granted the current decision; {@code false} if never asked
 * @param decidedAt when it was decided, or {@code null} if never asked
 */
@Schema(description = "A purpose and the patient's current decision")
public record PurposeConsentResponse(
    ConsentOptionResponse option, boolean granted, Instant decidedAt) {}
