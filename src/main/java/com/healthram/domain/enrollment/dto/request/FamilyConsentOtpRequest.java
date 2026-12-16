/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.healthram.common.validation.ValidMobileNumber;
import com.healthram.domain.enrollment.enums.ConsentBy;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Sends the consent OTP when adding a family member (screen 1.16, "OTP on his phone").
 *
 * @param mobileNumber the family member's 10-digit mobile number, or for someone under 18 the
 *     guardian's
 * @param consentBy {@code PATIENT} from 18, {@code GUARDIAN} under 18
 */
public record FamilyConsentOtpRequest(
    @Schema(example = "9437000088") @NotBlank @ValidMobileNumber String mobileNumber,
    @Schema(example = "PATIENT") @NotNull ConsentBy consentBy) {

  /** Returns a description without the mobile number, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "FamilyConsentOtpRequest[consentBy=" + consentBy + "]";
  }
}
