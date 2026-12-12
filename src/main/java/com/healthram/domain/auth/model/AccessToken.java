/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.time.Instant;

/**
 * A signed access token.
 *
 * @param value the compact JWT
 * @param tokenId the token's {@code jti}
 * @param expiresAt when the token expires
 */
public record AccessToken(String value, String tokenId, Instant expiresAt) {}
