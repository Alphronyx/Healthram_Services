/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import com.healthram.common.util.SecureTokens;

import lombok.RequiredArgsConstructor;

/**
 * Staff invitation links in Redis.
 *
 * <p>Only the SHA-256 of a token is stored, so a Redis dump cannot be used to take over an account.
 * Each account has at most one live link: issuing a new one invalidates the previous one.
 *
 * <ul>
 *   <li>{@code auth:invite:<sha256(token)>} → account id, expiring with the link
 *   <li>{@code auth:invite:user:<account id>} → the hash of its live link
 * </ul>
 */
@Repository
@RequiredArgsConstructor
public class StaffInvitationRepository {

  private static final String TOKEN_PREFIX = "auth:invite:";
  private static final String USER_PREFIX = "auth:invite:user:";

  /** Replaces an account's link atomically: deletes the old token, stores the new one. */
  private static final RedisScript<Long> REPLACE =
      RedisScript.of(
          """
          local old = redis.call('GET', KEYS[2])
          if old then redis.call('DEL', ARGV[3] .. old) end
          redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[2])
          redis.call('SET', KEYS[2], ARGV[4], 'PX', ARGV[2])
          return 1
          """,
          Long.class);

  /** Uses a link once: returns the account id and deletes both keys, or nil if unknown. */
  private static final RedisScript<String> CONSUME =
      RedisScript.of(
          """
          local uid = redis.call('GET', KEYS[1])
          if not uid then return nil end
          redis.call('DEL', KEYS[1])
          local userKey = ARGV[1] .. uid
          if redis.call('GET', userKey) == ARGV[2] then redis.call('DEL', userKey) end
          return uid
          """,
          String.class);

  /** Invalidates an account's live link, if any. */
  private static final RedisScript<Long> REVOKE =
      RedisScript.of(
          """
          local old = redis.call('GET', KEYS[1])
          if old then redis.call('DEL', ARGV[1] .. old) end
          return redis.call('DEL', KEYS[1])
          """,
          Long.class);

  private final StringRedisTemplate redis;

  /**
   * Stores a new link for an account, invalidating its previous one.
   *
   * @param token the raw token sent to the person
   * @param userId the account
   * @param ttl how long it is valid
   */
  public void issue(String token, UUID userId, Duration ttl) {
    var hash = SecureTokens.sha256Hex(token);
    redis.execute(
        REPLACE,
        List.of(TOKEN_PREFIX + hash, USER_PREFIX + userId),
        userId.toString(),
        Long.toString(ttl.toMillis()),
        TOKEN_PREFIX,
        hash);
  }

  /**
   * Looks a link up without using it.
   *
   * @param token the raw token
   * @return the account, or empty if unknown or expired
   */
  public Optional<UUID> peek(String token) {
    return Optional.ofNullable(
            redis.opsForValue().get(TOKEN_PREFIX + SecureTokens.sha256Hex(token)))
        .map(UUID::fromString);
  }

  /**
   * Uses a link: it works once only, even under concurrent requests.
   *
   * @param token the raw token
   * @return the account, or empty if unknown, expired or already used
   */
  public Optional<UUID> consume(String token) {
    var hash = SecureTokens.sha256Hex(token);
    return Optional.ofNullable(
            redis.execute(CONSUME, List.of(TOKEN_PREFIX + hash), USER_PREFIX, hash))
        .map(UUID::fromString);
  }

  /**
   * Invalidates an account's live link, for example when the account is disabled.
   *
   * @param userId the account
   */
  public void revoke(UUID userId) {
    redis.execute(REVOKE, List.of(USER_PREFIX + userId), TOKEN_PREFIX);
  }

  /**
   * Reports whether an account has a live link.
   *
   * @param userId the account
   * @return {@code true} if one is waiting to be used
   */
  public boolean isPending(UUID userId) {
    return Boolean.TRUE.equals(redis.hasKey(USER_PREFIX + userId));
  }
}
