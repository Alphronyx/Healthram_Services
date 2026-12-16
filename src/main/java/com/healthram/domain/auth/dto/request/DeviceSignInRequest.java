/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.domain.auth.enums.DeviceSignInMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Signs in with a PIN, fingerprint or face on a phone where it was turned on.
 *
 * @param deviceSignInId the id returned when sign-in was turned on for this phone
 * @param challengeId the id of the challenge from {@code /challenge}
 * @param method {@code PIN} or {@code BIOMETRIC}
 * @param pin the PIN; required for {@code PIN}, refused for {@code BIOMETRIC}
 * @param signature the DER ECDSA signature, Base64, over the UTF-8 bytes of the challenge text:
 *     with the PIN key for {@code PIN}, with the biometric key for {@code BIOMETRIC}
 * @param device the phone; its {@code installationId} must be the one used at OTP sign-in
 */
public record DeviceSignInRequest(
    @NotNull UUID deviceSignInId,
    @NotBlank @Size(max = 64) String challengeId,
    @NotNull DeviceSignInMethod method,
    @Schema(example = "4826") @Pattern(regexp = "\\d{4,6}", message = "must be digits") String pin,
    @Schema(example = "MEUCIQDx...") @NotBlank @Size(max = 512) String signature,
    @NotNull @Valid DeviceRequest device) {

  /** Returns a description without the PIN or signature, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "DeviceSignInRequest[deviceSignInId="
        + deviceSignInId
        + ", method="
        + method
        + ", pin=****, device="
        + device
        + "]";
  }
}
