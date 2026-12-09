/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.infrastructure.cache;

import java.time.Duration;
import java.util.Optional;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import com.healthram.common.constant.CacheKeyConstants;

import lombok.RequiredArgsConstructor;

/**
 * Redis-backed cache operations for OTP state management.
 *
 * <p>All key prefixes are defined in {@link CacheKeyConstants}. Use this component from {@link
 * com.healthram.domain.auth.service.OtpService} only.
 */
@Component
@RequiredArgsConstructor
public class OtpCacheService {

  private final RedisTemplate<String, Object> redisTemplate;

  public void storeOtp(String mobileNumber, String otp, Duration ttl) {
    redisTemplate.opsForValue().set(CacheKeyConstants.OTP_VALUE + mobileNumber, otp, ttl);
  }

  public Optional<String> getOtp(String mobileNumber) {
    return Optional.ofNullable(
            redisTemplate.opsForValue().get(CacheKeyConstants.OTP_VALUE + mobileNumber))
        .map(Object::toString);
  }

  public void deleteOtp(String mobileNumber) {
    redisTemplate.delete(CacheKeyConstants.OTP_VALUE + mobileNumber);
  }

  public boolean isLocked(String mobileNumber) {
    return Boolean.TRUE.equals(redisTemplate.hasKey(CacheKeyConstants.OTP_LOCK + mobileNumber));
  }

  public void lock(String mobileNumber, Duration duration) {
    redisTemplate.opsForValue().set(CacheKeyConstants.OTP_LOCK + mobileNumber, "1", duration);
  }

  public Long incrementAttempts(String mobileNumber, Duration ttl) {
    var key = CacheKeyConstants.OTP_ATTEMPTS + mobileNumber;
    var count = redisTemplate.opsForValue().increment(key, 1L);
    if (count != null && count == 1L) {
      redisTemplate.expire(key, ttl);
    }
    return count;
  }

  public void storeDeliveryOtp(String orderId, String otp, Duration ttl) {
    redisTemplate.opsForValue().set(CacheKeyConstants.DELIVERY_OTP + orderId, otp, ttl);
  }

  public Optional<String> getDeliveryOtp(String orderId) {
    return Optional.ofNullable(
            redisTemplate.opsForValue().get(CacheKeyConstants.DELIVERY_OTP + orderId))
        .map(Object::toString);
  }
}
