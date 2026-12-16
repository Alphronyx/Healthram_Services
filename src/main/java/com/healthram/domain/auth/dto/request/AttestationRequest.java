/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.healthram.domain.auth.enums.DevicePlatform;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Proof that a request comes from the genuine HealthRam app on a real phone, or from a person on
 * the website. It is bound to a challenge from {@code POST /v1/auth/attestation/challenge} and to
 * the mobile number, as {@code requestHash = base64url(SHA-256(challenge + ":" + mobileE164))}.
 *
 * @param platform which proof this is
 * @param challenge the challenge, used once
 * @param token ANDROID: the Play Integrity token made with {@code requestHash}. IOS: the App Attest
 *     assertion (Base64) over the client data {@code challenge + ":" + mobileE164}. WEB: the
 *     Turnstile token made with {@code cData = requestHash}.
 * @param keyId IOS only: the App Attest key id registered at {@code
 *     /v1/auth/attestation/apple-keys}
 */
public record AttestationRequest(
    @Schema(example = "ANDROID") @NotNull DevicePlatform platform,
    @Schema(example = "q8Zr3n…") @NotBlank @Size(max = 64) String challenge,
    @NotBlank @Size(max = 8192) String token,
    @Size(max = 64) String keyId) {

  /** Returns a description without the token. */
  @Override
  public String toString() {
    return "AttestationRequest[platform=" + platform + ", token=****]";
  }
}
