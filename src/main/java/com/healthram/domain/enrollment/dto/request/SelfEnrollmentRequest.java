/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import com.healthram.domain.consent.dto.request.ConsentChoicesRequest;
import com.healthram.domain.enrollment.enums.SignUpChannel;
import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.patient.dto.request.CurrentMedicinesRequest;
import com.healthram.domain.patient.dto.request.HealthProfileRequest;
import com.healthram.domain.patient.dto.request.PersonalDetailsRequest;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The account holder's own profile: every sign-up screen sent together when the patient taps Create
 * account on 1.12, so a half-made profile is never saved.
 *
 * @param person about you (1.7, 6.4)
 * @param address delivery address (1.8, 1.9, 6.5)
 * @param healthProfile allergies, conditions and pregnancy (1.10); {@code null} if skipped
 * @param currentMedicines current medicines (1.11); {@code null} if skipped
 * @param consents consents (1.12, 6.7)
 * @param channel app or website; {@code APP} if not given
 */
public record SelfEnrollmentRequest(
    @Valid @NotNull PersonalDetailsRequest person,
    @Valid @NotNull AddressRequest address,
    @Schema(
            description =
                "Screen 1.10, allergies, conditions and pregnancy. Leave out if the patient tapped"
                    + " Skip")
        @Valid
        HealthProfileRequest healthProfile,
    @Schema(description = "Screen 1.11, current medicines. Leave out if the patient tapped Skip")
        @Valid
        CurrentMedicinesRequest currentMedicines,
    @Valid @NotNull ConsentChoicesRequest consents,
    @Schema(example = "APP") SignUpChannel channel) {

  /** Returns a description without personal or health data, so neither leaks into logs. */
  @Override
  public String toString() {
    return "SelfEnrollmentRequest["
        + address
        + ", healthProfile="
        + (healthProfile != null)
        + ", currentMedicines="
        + (currentMedicines != null)
        + "]";
  }
}
