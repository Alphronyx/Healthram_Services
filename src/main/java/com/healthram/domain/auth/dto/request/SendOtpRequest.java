/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import com.healthram.common.validation.ValidMobileNumber;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request to send a sign-in OTP to a patient.
 *
 * @param mobileNumber the patient's Indian mobile number, with or without {@code +91}
 * @param language the language chosen on screen 1.1 ({@code en}, {@code hi}, {@code or}); the SMS
 *     is written in it. Optional: without it, the saved language of an existing account is used,
 *     else English.
 * @param attestation proof that the request comes from the genuine app or a person on the website;
 *     required when {@code ATTESTATION_MODE=enforce}
 */
public record SendOtpRequest(
    @Schema(example = "9876543210") @NotBlank @ValidMobileNumber String mobileNumber,
    @Schema(example = "or") @Pattern(regexp = "[a-z]{2}", message = "must be a language code")
        String language,
    @Valid AttestationRequest attestation) {

  /** Returns a description without the mobile number, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "SendOtpRequest[mobileNumber=****, language="
        + language
        + ", attestation="
        + (attestation == null ? null : attestation.platform())
        + "]";
  }
}
