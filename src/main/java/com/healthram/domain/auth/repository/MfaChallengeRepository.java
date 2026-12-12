/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import com.healthram.domain.auth.model.MfaChallenge;

import lombok.RequiredArgsConstructor;

/**
 * Redis storage for staff sign-ins between the password step and the authenticator step.
 *
 * <p>Key {@code auth:mfa:<challengeId>} is a hash of {@code uid} (account id), {@code mode} ({@code
 * verify} or {@code enrol}), {@code seed} (for an enrolment: the new TOTP seed, already encrypted)
 * and {@code tries} (wrong codes so far). It expires on its own; the challenge id is a random 256
 * bit value, so it cannot be guessed. This state is short-lived and worthless after expiry, which
 * is why it lives in Redis rather than PostgreSQL.
 */
@Repository
@RequiredArgsConstructor
public class MfaChallengeRepository {

  private static final String PREFIX = "auth:mfa:";

  /** Counts one wrong code; returns the new count, or -1 if the challenge is gone. */
  private static final RedisScript<Long> COUNT_FAILURE =
      RedisScript.of(
          """
          if redis.call('EXISTS', KEYS[1]) == 0 then return -1 end
          return redis.call('HINCRBY', KEYS[1], 'tries', 1)
          """,
          Long.class);

  private final StringRedisTemplate redis;

  /**
   * Stores a challenge.
   *
   * @param challengeId the challenge id
   * @param challenge the challenge
   * @param ttl how long it is valid
   */
  public void save(String challengeId, MfaChallenge challenge, Duration ttl) {
    var key = PREFIX + challengeId;
    var fields =
        challenge.enrolment()
            ? Map.of(
                "uid",
                challenge.accountId().toString(),
                "mode",
                "enrol",
                "seed",
                Base64.getEncoder().encodeToString(challenge.pendingSecret()),
                "tries",
                "0")
            : Map.of("uid", challenge.accountId().toString(), "mode", "verify", "tries", "0");
    redis.opsForHash().putAll(key, fields);
    redis.expire(key, ttl);
  }

  /**
   * Finds a challenge.
   *
   * @param challengeId the challenge id
   * @return the challenge, or empty if unknown or expired
   */
  public Optional<MfaChallenge> find(String challengeId) {
    Map<Object, Object> fields = redis.opsForHash().entries(PREFIX + challengeId);
    if (fields.isEmpty() || fields.get("uid") == null) {
      return Optional.empty();
    }
    var enrolment = "enrol".equals(fields.get("mode"));
    var seed = (String) fields.get("seed");
    return Optional.of(
        new MfaChallenge(
            UUID.fromString((String) fields.get("uid")),
            enrolment,
            seed == null ? null : Base64.getDecoder().decode(seed)));
  }

  /**
   * Counts one wrong code.
   *
   * @param challengeId the challenge id
   * @return wrong codes so far, or -1 if the challenge is gone
   */
  public long countFailure(String challengeId) {
    var result = redis.execute(COUNT_FAILURE, List.of(PREFIX + challengeId));
    return result == null ? -1 : result;
  }

  /**
   * Deletes a challenge. Only one of several concurrent callers gets {@code true}, which makes each
   * challenge single-use.
   *
   * @param challengeId the challenge id
   * @return {@code true} if this call deleted it
   */
  public boolean consume(String challengeId) {
    return Boolean.TRUE.equals(redis.delete(PREFIX + challengeId));
  }
}
