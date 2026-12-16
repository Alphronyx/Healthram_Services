/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import com.healthram.common.util.SecureTokens;

import lombok.RequiredArgsConstructor;

/**
 * One-time challenges for app and website proofs, in Redis. Only a hash of the challenge is stored.
 * Using a challenge deletes it, so a captured proof cannot be replayed.
 */
@Repository
@RequiredArgsConstructor
public class AttestationChallengeRepository {

  private static final String PREFIX = "auth:attest:";

  private final StringRedisTemplate redis;

  /**
   * Stores a new challenge.
   *
   * @param challenge the challenge sent to the client
   * @param ttl how long it is valid
   */
  public void save(String challenge, Duration ttl) {
    redis.opsForValue().set(key(challenge), "1", ttl);
  }

  /**
   * Uses a challenge: it is valid once, and only before it expires.
   *
   * @param challenge the challenge sent back by the client
   * @return {@code true} if it was issued, not yet used and not expired
   */
  public boolean consume(String challenge) {
    // DEL is atomic: of two requests with the same challenge, only one sees it deleted.
    return Boolean.TRUE.equals(redis.delete(key(challenge)));
  }

  private static String key(String challenge) {
    return PREFIX + SecureTokens.sha256Hex(challenge);
  }
}
