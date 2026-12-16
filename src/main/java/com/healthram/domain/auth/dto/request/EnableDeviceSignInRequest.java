/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Turns on PIN sign-in, and optionally fingerprint or face sign-in, on the phone of the current
 * session. Allowed only soon after an OTP sign-in.
 *
 * @param pin the PIN the person chose, as digits
 * @param deviceKey the public key of a key pair the app created in the phone's secure hardware (EC
 *     P-256), Base64: X.509 SubjectPublicKeyInfo (Android) or the 65-byte uncompressed point (iOS).
 *     It signs PIN sign-ins, so it must not require a fingerprint.
 * @param biometricKey optional: the public key of a second key pair whose use requires a
 *     fingerprint or face check (Android {@code setUserAuthenticationRequired}, iOS {@code
 *     .biometryCurrentSet}); same format. Leave it out if the person did not choose fingerprint or
 *     face.
 */
public record EnableDeviceSignInRequest(
    @Schema(example = "4826") @NotBlank @Pattern(regexp = "\\d{4,6}", message = "must be digits")
        String pin,
    @Schema(example = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...") @NotBlank @Size(max = 512)
        String deviceKey,
    @Size(max = 512) String biometricKey) {

  /** Returns a description without the PIN, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "EnableDeviceSignInRequest[pin=****, biometric=" + (biometricKey != null) + "]";
  }
}
