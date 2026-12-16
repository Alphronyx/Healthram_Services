/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.privacy.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Confirms a sensitive change with the OTP.
 *
 * @param otp the OTP from {@code POST /v1/me/sensitive-action/otp}
 */
public record OtpConfirmationRequest(
    @Schema(example = "307151") @NotBlank @Pattern(regexp = "\\d{6}") String otp) {

  /** Returns a description without the OTP. */
  @Override
  public String toString() {
    return "OtpConfirmationRequest[]";
  }
}
