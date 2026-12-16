/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.privacy.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * "Close an account" for a family member who has died (screen 5.11).
 *
 * @param reason why, kept in the status history
 * @param otp the OTP from {@code POST /v1/me/sensitive-action/otp}
 */
public record CloseProfileRequest(
    @Schema(example = "Passed away") @NotBlank @Size(max = 200) String reason,
    @Schema(example = "307151") @NotBlank @Pattern(regexp = "\\d{6}") String otp) {

  /** Returns a description without the reason or the OTP. */
  @Override
  public String toString() {
    return "CloseProfileRequest[]";
  }
}
