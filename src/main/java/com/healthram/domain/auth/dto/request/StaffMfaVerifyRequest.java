/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Second step of staff sign-in: the 6-digit code from the authenticator app. For a first sign-in,
 * this code also confirms that the authenticator was set up correctly.
 *
 * @param challengeId the challenge id returned by the first step
 * @param code the code shown in the authenticator app
 * @param device the device signing in, if the client identifies one
 */
public record StaffMfaVerifyRequest(
    @NotBlank @Size(max = 128) String challengeId,
    @Schema(example = "492039") @NotBlank @Pattern(regexp = "\\d{6}", message = "must be 6 digits")
        String code,
    @Valid DeviceRequest device) {

  /** Returns a description without secrets, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "StaffMfaVerifyRequest[challengeId=****, code=****, device=" + device + "]";
  }
}
