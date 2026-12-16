/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import com.healthram.domain.patient.enums.LocationSource;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Where the door is, from "Use my current location" or a pin on a map (screen 1.8), so that the
 * delivery rider can find an address that the text alone does not pin down. Only places in India
 * are accepted.
 *
 * @param latitude degrees north, WGS 84
 * @param longitude degrees east, WGS 84
 * @param accuracyMeters the phone's accuracy radius, when it gives one
 * @param source a position fix or a pin
 */
public record GeoLocationRequest(
    @Schema(example = "20.296059")
        @NotNull
        @DecimalMin(value = "6.0", message = "must be in India")
        @DecimalMax(value = "37.5", message = "must be in India")
        Double latitude,
    @Schema(example = "85.824539")
        @NotNull
        @DecimalMin(value = "68.0", message = "must be in India")
        @DecimalMax(value = "97.5", message = "must be in India")
        Double longitude,
    @Schema(example = "12") @PositiveOrZero @Max(10_000) Integer accuracyMeters,
    @Schema(example = "GPS") @NotNull LocationSource source) {

  /** Returns a description without the position, which is personal data. */
  @Override
  public String toString() {
    return "GeoLocationRequest[source=" + source + "]";
  }
}
