/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.time.Instant;

/**
 * The tokens returned when a session starts or is refreshed.
 *
 * @param subject who the tokens are for
 * @param accessToken the signed access token
 * @param refreshToken the opaque refresh token; returned to the client once and stored only hashed
 * @param refreshTokenExpiresAt when the refresh token expires if unused (idle timeout, capped by
 *     the session's absolute timeout)
 */
public record IssuedTokens(
    TokenSubject subject,
    AccessToken accessToken,
    String refreshToken,
    Instant refreshTokenExpiresAt) {}
