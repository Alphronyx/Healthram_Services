/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.infrastructure.cache;

import java.time.Duration;
import java.util.List;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.RateLimitExceededException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Fixed-window {@link RateLimiter} backed by Redis.
 *
 * <p>The counter increment and expiry run in one Lua script, so the limit holds across concurrent
 * requests and across application instances.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisRateLimiter implements RateLimiter {

  private static final String KEY_PREFIX = "rl:";

  /** Increments the counter, sets its expiry on first use; returns {count, remaining ms}. */
  @SuppressWarnings("rawtypes")
  private static final RedisScript<List> INCREMENT_SCRIPT =
      RedisScript.of(
          """
          local count = redis.call('INCR', KEYS[1])
          local ttl = redis.call('PTTL', KEYS[1])
          if ttl < 0 then
            redis.call('PEXPIRE', KEYS[1], ARGV[1])
            ttl = tonumber(ARGV[1])
          end
          return {count, ttl}
          """,
          List.class);

  private final StringRedisTemplate redis;

  /** {@inheritDoc} */
  @Override
  public void consume(String key, int limit, Duration window) {
    List<?> result =
        redis.execute(
            INCREMENT_SCRIPT, List.of(KEY_PREFIX + key), String.valueOf(window.toMillis()));
    long count = ((Number) result.get(0)).longValue();
    if (count > limit) {
      var retryAfter = Duration.ofMillis(((Number) result.get(1)).longValue());
      log.warn("Rate limit exceeded: key={}, limit={}, window={}", key, limit, window);
      throw new RateLimitExceededException(
          ErrorCode.RATE_LIMITED, retryAfter, Math.max(1, retryAfter.toSeconds()));
    }
  }
}
