/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;

/**
 * Remembers refresh tokens that were replaced by a refresh, so that a replay can be recognised (RFC
 * 9700 §4.14.2): if a replaced token comes back, someone else may hold it, and the session is
 * ended.
 *
 * <p>{@code identity.session} keeps only the current token's hash, so the replaced hashes live in
 * Redis, each until its session's absolute expiry. Keys hold SHA-256 hashes, never tokens.
 */
@Repository
@RequiredArgsConstructor
public class RetiredRefreshTokenRepository {

  private static final String PREFIX = "auth:rt:retired:";

  private final StringRedisTemplate redis;

  /**
   * Remembers a replaced token.
   *
   * @param tokenHash SHA-256 of the replaced token
   * @param sessionId the session it belonged to
   * @param ttl how long to remember it: until the session expires
   */
  public void retire(String tokenHash, UUID sessionId, Duration ttl) {
    if (!ttl.isNegative() && !ttl.isZero()) {
      redis.opsForValue().set(PREFIX + tokenHash, sessionId.toString(), ttl);
    }
  }

  /**
   * Finds the session a replaced token belonged to.
   *
   * @param tokenHash SHA-256 of the presented token
   * @return the session id, if the token was replaced earlier
   */
  public Optional<UUID> findSession(String tokenHash) {
    return Optional.ofNullable(redis.opsForValue().get(PREFIX + tokenHash)).map(UUID::fromString);
  }
}
