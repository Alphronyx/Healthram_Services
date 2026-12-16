/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import com.healthram.domain.patient.enums.LocationSource;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The saved position of an address.
 *
 * @param latitude degrees north, 6 decimals (about 10 cm)
 * @param longitude degrees east, 6 decimals
 * @param accuracyMeters the phone's accuracy radius, if known
 * @param source a position fix or a pin
 */
public record GeoLocationResponse(
    @Schema(example = "20.296059") double latitude,
    @Schema(example = "85.824539") double longitude,
    @Schema(example = "12") Integer accuracyMeters,
    @Schema(example = "GPS") LocationSource source) {}
