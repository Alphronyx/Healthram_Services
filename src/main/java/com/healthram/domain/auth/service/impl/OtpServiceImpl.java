/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.exception.RateLimitExceededException;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.common.util.SecureTokens;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.config.AuthProperties;
import com.healthram.domain.auth.entity.OtpChallenge;
import com.healthram.domain.auth.entity.OtpThrottle;
import com.healthram.domain.auth.enums.OtpPurpose;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.model.OtpDispatch;
import com.healthram.domain.auth.model.OtpVerification;
import com.healthram.domain.auth.repository.OtpChallengeRepository;
import com.healthram.domain.auth.repository.OtpThrottleRepository;
import com.healthram.domain.auth.service.KeyedHasher;
import com.healthram.domain.auth.service.OtpService;
import com.healthram.domain.auth.service.RateLimitGuard;
import com.healthram.domain.auth.service.SecurityAuditLogger;
import com.healthram.domain.notification.service.SmsService;

import lombok.RequiredArgsConstructor;

/**
 * {@link OtpService} backed by {@code identity.otp_challenge} and {@code identity.otp_throttle}.
 *
 * <ul>
 *   <li>Every check-then-update runs in one transaction that first locks the number's throttle row,
 *       so concurrent requests for one number are serialised.
 *   <li>The SMS is sent after that transaction commits: a slow gateway never holds a lock.
 *   <li>A wrong code is reported after the transaction commits, so the count is kept although an
 *       exception is thrown.
 *   <li>The stored value is {@code HMAC-SHA256(code, server key)}, as the schema specifies.
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class OtpServiceImpl implements OtpService {

  private final OtpChallengeRepository challengeRepository;
  private final OtpThrottleRepository throttleRepository;
  private final SmsService smsService;
  private final KeyedHasher keyedHasher;
  private final RateLimitGuard rateLimitGuard;
  private final SecurityAuditLogger auditLogger;
  private final AuthProperties authProperties;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public OtpDispatch issue(
      OtpPurpose purpose,
      String mobileE164,
      UUID userId,
      String languageCode,
      ClientContext client) {
    var settings = authProperties.otp();
    rateLimitGuard.perClientIp("otp-send", settings.maxSendsPerIpPerHour(), client);
    rateLimitGuard.perSubject(
        "otp-send", keyedHasher.hash(mobileE164), settings.maxSendsPerMobilePerHour(), client);

    var otp = SecureTokens.randomDigits(settings.length());
    var now = clock.instant();
    var expiresAt = now.plus(settings.ttl());
    OtpChallenge challenge =
        transactionTemplate.execute(
            tx -> {
              var throttle = lockThrottle(mobileE164, now);
              if (throttle.isLocked(now)) {
                throw locked(Duration.between(now, throttle.getLockedUntil()));
              }
              challengeRepository
                  .findFirstByMobileE164AndPurposeOrderByCreatedAtDesc(mobileE164, purpose)
                  .filter(latest -> now.isBefore(latest.getResendAllowedAt()))
                  .ifPresent(
                      latest -> {
                        var wait = Duration.between(now, latest.getResendAllowedAt());
                        throw new RateLimitExceededException(
                            ErrorCode.OTP_RESEND_TOO_SOON, wait, ceilSeconds(wait));
                      });
              return challengeRepository.save(
                  OtpChallenge.issue(
                      purpose,
                      mobileE164,
                      userId,
                      keyedHasher.hash(otp),
                      settings.maxVerifyAttempts(),
                      now,
                      now.plus(settings.resendCooldown()),
                      expiresAt,
                      client.ipAddress()));
            });

    var masked = PhoneNumbers.mask(mobileE164);
    try {
      smsService.sendOtp(mobileE164, languageCode, otp, settings.ttl().toMinutes());
    } catch (RuntimeException e) {
      // Not sent: remove it, so that the user can ask again at once.
      transactionTemplate.executeWithoutResult(tx -> challengeRepository.delete(challenge));
      throw e instanceof HealthRamException h
          ? h
          : new HealthRamException(ErrorCode.SERVICE_UNAVAILABLE, "SMS gateway failed: " + e);
    }
    auditLogger.record(SecurityEvent.OTP_SENT, userId, masked, client, purpose.name());
    return new OtpDispatch(masked, expiresAt, settings.ttl(), settings.resendCooldown());
  }

  /** {@inheritDoc} */
  @Override
  public UUID verify(OtpPurpose purpose, String mobileE164, String otp, ClientContext client) {
    rateLimitGuard.perClientIp(
        "otp-verify", authProperties.otp().maxVerifiesPerIpPerHour(), client);
    var now = clock.instant();
    OtpVerification outcome =
        transactionTemplate.execute(tx -> check(purpose, mobileE164, otp, now));
    var masked = PhoneNumbers.mask(mobileE164);
    return switch (outcome) {
        // Accepted; the caller records what it proves.
      case OtpVerification.Verified verified -> verified.challengeId();
      case OtpVerification.WrongCode wrong -> {
        auditLogger.record(SecurityEvent.OTP_FAILED, null, masked, client, purpose.name());
        throw new HealthRamException(ErrorCode.INVALID_OTP, wrong.attemptsLeft())
            .withDetail("attemptsLeft", wrong.attemptsLeft());
      }
      case OtpVerification.Locked lock -> {
        auditLogger.record(SecurityEvent.OTP_LOCKED, null, masked, client, purpose.name());
        throw locked(lock.remaining());
      }
      case OtpVerification.NoActiveCode none -> throw new HealthRamException(ErrorCode.OTP_EXPIRED);
    };
  }

  private OtpVerification check(OtpPurpose purpose, String mobileE164, String otp, Instant now) {
    var settings = authProperties.otp();
    var throttle = lockThrottle(mobileE164, now);
    if (throttle.isLocked(now)) {
      return new OtpVerification.Locked(Duration.between(now, throttle.getLockedUntil()));
    }
    var latest =
        challengeRepository
            .findFirstByMobileE164AndPurposeOrderByCreatedAtDesc(mobileE164, purpose)
            .filter(challenge -> challenge.isActive(now));
    if (latest.isEmpty()) {
      return new OtpVerification.NoActiveCode();
    }
    var challenge = latest.get();
    if (SecureTokens.constantTimeEquals(challenge.getOtpHmac(), keyedHasher.hash(otp))) {
      challenge.markVerified(now);
      throttle.reset(now);
      return new OtpVerification.Verified(challenge.getId());
    }
    challenge.recordWrongCode();
    var left = throttle.recordFailure(settings.maxVerifyAttempts(), settings.lockout(), now);
    return left == 0
        ? new OtpVerification.Locked(settings.lockout())
        : new OtpVerification.WrongCode(left);
  }

  private OtpThrottle lockThrottle(String mobileE164, Instant now) {
    throttleRepository.ensureExists(mobileE164, now);
    return throttleRepository
        .findForUpdate(mobileE164)
        .orElseThrow(() -> new IllegalStateException("otp_throttle row missing after insert"));
  }

  private static RateLimitExceededException locked(Duration remaining) {
    return new RateLimitExceededException(
        ErrorCode.OTP_LOCKED, remaining, Math.max(1, (ceilSeconds(remaining) + 59) / 60));
  }

  private static long ceilSeconds(Duration duration) {
    return Math.max(1, duration.toSeconds() + (duration.toNanosPart() > 0 ? 1 : 0));
  }
}
