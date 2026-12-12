/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

import com.healthram.common.validation.ValidMobileNumber;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request to send a sign-in OTP to a patient.
 *
 * @param mobileNumber the patient's Indian mobile number, with or without {@code +91}
 */
public record SendOtpRequest(
    @Schema(example = "9876543210") @NotBlank @ValidMobileNumber String mobileNumber) {

  /** Returns a description without the mobile number, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "SendOtpRequest[mobileNumber=****]";
  }
}
