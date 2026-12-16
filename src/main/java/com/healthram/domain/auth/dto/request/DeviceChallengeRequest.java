/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/**
 * Asks for a one-time challenge to sign, before a PIN or fingerprint sign-in.
 *
 * @param deviceSignInId the id returned when sign-in was turned on for this phone
 */
public record DeviceChallengeRequest(@NotNull UUID deviceSignInId) {}
