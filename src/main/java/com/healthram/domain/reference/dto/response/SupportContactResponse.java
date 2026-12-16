/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.dto.response;

import java.time.LocalTime;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A phone number patients can call (screens 1.2 and 1.4).
 *
 * @param phoneE164 the number to dial, for a {@code tel:} link
 * @param displayNumber the number as shown
 * @param opensAt when calls are answered from, India time; {@code null} for 24 hours
 * @param closesAt when calls are answered until, India time; {@code null} for 24 hours. Earlier
 *     than {@code opensAt} means overnight.
 * @param timeZone the time zone of the hours
 * @param answeredNow whether calls are answered at the time of the response
 * @param active whether the apps show it; always {@code true} in {@code /v1/app-config}
 */
public record SupportContactResponse(
    @Schema(example = "+9118001234567") String phoneE164,
    @Schema(example = "1800-123-4567") String displayNumber,
    @Schema(example = "08:00", type = "string") LocalTime opensAt,
    @Schema(example = "20:00", type = "string") LocalTime closesAt,
    @Schema(example = "Asia/Kolkata") String timeZone,
    boolean answeredNow,
    boolean active) {}
