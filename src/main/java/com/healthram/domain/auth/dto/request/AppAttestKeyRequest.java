/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Registers an Apple App Attest key, once per app installation, before the first sign-in OTP.
 *
 * @param keyId the key id from {@code DCAppAttestService.generateKey}, Base64
 * @param attestation the attestation object from {@code attestKey}, Base64
 * @param challenge a challenge from {@code /v1/auth/attestation/challenge}; the app passes {@code
 *     SHA-256(challenge)} to {@code attestKey} as the client data hash
 */
public record AppAttestKeyRequest(
    @Schema(example = "bXlLZXlJZA==") @NotBlank @Size(max = 64) String keyId,
    @NotBlank @Size(max = 16384) String attestation,
    @NotBlank @Size(max = 64) String challenge) {}
