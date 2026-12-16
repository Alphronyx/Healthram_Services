/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.healthram.common.validation.ValidMobileNumber;
import com.healthram.domain.patient.enums.GuardianRelationship;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The parent or guardian who consents for a patient under 18 (screen 1.16). The OTP goes to the
 * guardian's mobile number, and the guardian is shown on the account.
 *
 * @param name the guardian's full name
 * @param relationship mother, father, legal guardian or other
 * @param mobileNumber the guardian's 10-digit mobile number
 */
public record GuardianRequest(
    @Schema(example = "Ravi Iyer") @NotBlank @Size(max = 120) String name,
    @Schema(example = "FATHER") @NotNull GuardianRelationship relationship,
    @Schema(example = "9437000009") @NotBlank @ValidMobileNumber String mobileNumber) {

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "GuardianRequest[relationship=" + relationship + "]";
  }
}
