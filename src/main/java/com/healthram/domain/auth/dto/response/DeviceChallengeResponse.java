/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.time.Instant;

/**
 * A one-time challenge for a PIN or fingerprint sign-in.
 *
 * @param challengeId send it back with the signature
 * @param challenge the text to sign, as UTF-8 bytes, exactly as given
 * @param expiresAt it can be used once, until then
 */
public record DeviceChallengeResponse(String challengeId, String challenge, Instant expiresAt) {}
