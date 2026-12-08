/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.common.constant.CacheKeyConstants;
import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.exception.InvalidOtpException;
import com.healthram.common.exception.OtpExpiredException;
import com.healthram.common.util.OtpUtil;
import com.healthram.config.AppProperties;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Service for OTP lifecycle management.
 *
 * <p>OTP rules (BRD-compliant):
 *
 * <ul>
 *   <li>6 digits, valid for 5 minutes (configurable).
 *   <li>Can be resent after 30 seconds (configurable).
 *   <li>Sign-in pauses for 15 minutes after 3 wrong attempts (configurable).
 * </ul>
 *
 * <p>All state is stored in Redis with TTL. No OTP data is persisted to the database.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

  private final RedisTemplate<String, Object> redisTemplate;
  private final AppProperties appProperties;

  /**
   * Generates and stores a new OTP for the given mobile number.
   *
   * @param mobileNumber normalised 10-digit mobile number
   * @return the generated OTP (caller should send via SMS)
   * @throws HealthRamException HRAUTH007 if the account is locked
   * @throws HealthRamException HRAUTH008 if a resend is requested too soon
   */
  public String generateAndStore(String mobileNumber) {
    var sec = appProperties.security();

    // Check lockout
    if (Boolean.TRUE.equals(redisTemplate.hasKey(CacheKeyConstants.OTP_LOCK + mobileNumber))) {
      throw new HealthRamException(
          ErrorCodes.HRAUTH007,
          "Account is temporarily locked. Please try again in "
              + sec.otpLockoutMinutes()
              + " minutes.",
          HttpStatus.TOO_MANY_REQUESTS);
    }

    // Enforce resend delay
    if (Boolean.TRUE.equals(
        redisTemplate.hasKey(CacheKeyConstants.OTP_LAST_SENT + mobileNumber))) {
      throw new HealthRamException(
          ErrorCodes.HRAUTH008,
          "Please wait "
              + sec.otpResendDelaySeconds()
              + " seconds before requesting another OTP.",
          HttpStatus.TOO_MANY_REQUESTS);
    }

    var otp = OtpUtil.generateLoginOtp();
    var otpTtl = Duration.ofMinutes(sec.otpTtlMinutes());
    var resendDelay = Duration.ofSeconds(sec.otpResendDelaySeconds());

    redisTemplate.opsForValue().set(CacheKeyConstants.OTP_VALUE + mobileNumber, otp, otpTtl);
    redisTemplate
        .opsForValue()
        .set(CacheKeyConstants.OTP_LAST_SENT + mobileNumber, "1", resendDelay);
    // Reset attempt counter on new OTP
    redisTemplate.delete(CacheKeyConstants.OTP_ATTEMPTS + mobileNumber);

    log.info("OTP generated for mobile=****{}", mobileNumber.substring(mobileNumber.length() - 4));
    return otp;
  }

  /**
   * Validates the OTP and clears it from Redis on success.
   *
   * @param mobileNumber normalised 10-digit mobile number
   * @param submittedOtp OTP entered by the patient
   * @throws HealthRamException HRAUTH007 if locked
   * @throws OtpExpiredException HRAUTH002 if OTP has expired
   * @throws InvalidOtpException HRAUTH001 if OTP does not match
   */
  public void validate(String mobileNumber, String submittedOtp) {
    var sec = appProperties.security();
    var lockKey = CacheKeyConstants.OTP_LOCK + mobileNumber;
    var attemptsKey = CacheKeyConstants.OTP_ATTEMPTS + mobileNumber;
    var otpKey = CacheKeyConstants.OTP_VALUE + mobileNumber;

    // Check lockout first
    if (Boolean.TRUE.equals(redisTemplate.hasKey(lockKey))) {
      throw new HealthRamException(
          ErrorCodes.HRAUTH007,
          "Account is temporarily locked. Please try again later.",
          HttpStatus.TOO_MANY_REQUESTS);
    }

    // Check OTP exists (TTL expired)
    var stored = Optional.ofNullable(redisTemplate.opsForValue().get(otpKey)).map(Object::toString);
    if (stored.isEmpty()) {
      throw new OtpExpiredException();
    }

    // Compare OTP
    if (!stored.get().equals(submittedOtp)) {
      var attempts =
          redisTemplate.opsForValue().increment(attemptsKey, 1L);
      if (attempts == null) {
        attempts = 1L;
      }
      var lockoutDuration = Duration.ofMinutes(sec.otpLockoutMinutes());
      redisTemplate.expire(attemptsKey, lockoutDuration);

      var remaining = Math.max(0, sec.otpMaxAttempts() - attempts.intValue());

      if (remaining == 0) {
        redisTemplate.opsForValue().set(lockKey, "1", lockoutDuration);
        redisTemplate.delete(otpKey);
        throw new HealthRamException(
            ErrorCodes.HRAUTH007,
            "Too many wrong attempts. Sign-in is paused for "
                + sec.otpLockoutMinutes()
                + " minutes.",
            HttpStatus.TOO_MANY_REQUESTS);
      }

      throw new InvalidOtpException("OTP does not match", remaining);
    }

    // Success – clear OTP and attempt counter
    redisTemplate.delete(otpKey);
    redisTemplate.delete(attemptsKey);
    log.info("OTP validated successfully for mobile=****{}", mobileNumber.substring(mobileNumber.length() - 4));
  }
}
