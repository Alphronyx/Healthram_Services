/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * PIN sign-in was turned on for this phone.
 *
 * @param deviceSignInId keep it on the phone: every PIN or fingerprint sign-in sends it
 * @param expiresAt after this, the phone signs in with an OTP again
 * @param biometric {@code true} if fingerprint or face sign-in is on too
 */
public record DeviceSignInResponse(UUID deviceSignInId, Instant expiresAt, boolean biometric) {}
