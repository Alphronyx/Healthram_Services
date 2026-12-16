/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;

/**
 * One-time sign-in challenges for PIN and fingerprint sign-in, in Redis under {@code
 * auth:device:<challengeId>}. Each expires on its own and can be taken once: reading it deletes it,
 * so a captured signature cannot be replayed.
 */
@Repository
@RequiredArgsConstructor
public class DeviceChallengeRepository {

  private static final String PREFIX = "auth:device:";

  /** Reads and deletes in one step, so two requests cannot both take the same challenge. */
  private static final RedisScript<List> TAKE =
      RedisScript.of(
          """
          local fields = redis.call('HGETALL', KEYS[1])
          redis.call('DEL', KEYS[1])
          return fields
          """,
          List.class);

  private final StringRedisTemplate redis;

  /** A challenge as stored: the sign-in it belongs to and the text to sign. */
  public record Challenge(UUID deviceSignInId, String text) {}

  /**
   * Stores a challenge.
   *
   * @param challengeId the challenge id
   * @param challenge the challenge
   * @param ttl how long it is valid
   */
  public void save(String challengeId, Challenge challenge, Duration ttl) {
    var key = PREFIX + challengeId;
    redis
        .opsForHash()
        .putAll(
            key, Map.of("sid", challenge.deviceSignInId().toString(), "text", challenge.text()));
    redis.expire(key, ttl);
  }

  /**
   * Takes a challenge: returns it and deletes it.
   *
   * @param challengeId the challenge id
   * @return the challenge, if it existed and had not expired or been taken
   */
  public Optional<Challenge> take(String challengeId) {
    List<?> fields = redis.execute(TAKE, List.of(PREFIX + challengeId));
    if (fields == null || fields.isEmpty()) {
      return Optional.empty();
    }
    String sid = null;
    String text = null;
    for (var i = 0; i + 1 < fields.size(); i += 2) {
      var name = String.valueOf(fields.get(i));
      var value = String.valueOf(fields.get(i + 1));
      if ("sid".equals(name)) {
        sid = value;
      } else if ("text".equals(name)) {
        text = value;
      }
    }
    if (sid == null || text == null) {
      return Optional.empty();
    }
    return Optional.of(new Challenge(UUID.fromString(sid), text));
  }
}
