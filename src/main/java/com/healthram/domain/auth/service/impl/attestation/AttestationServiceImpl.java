/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.common.util.SecureTokens;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.config.AttestationProperties;
import com.healthram.domain.auth.dto.request.AppAttestKeyRequest;
import com.healthram.domain.auth.dto.request.AttestationRequest;
import com.healthram.domain.auth.dto.response.AttestationChallengeResponse;
import com.healthram.domain.auth.entity.AppAttestKey;
import com.healthram.domain.auth.enums.AttestationMode;
import com.healthram.domain.auth.enums.DevicePlatform;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.repository.AppAttestKeyRepository;
import com.healthram.domain.auth.repository.AttestationChallengeRepository;
import com.healthram.domain.auth.service.AttestationService;
import com.healthram.domain.auth.service.RateLimitGuard;
import com.healthram.domain.auth.service.SecurityAuditLogger;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

/**
 * Applies {@code ATTESTATION_MODE} to "send OTP" requests and keeps the challenges and App Attest
 * keys. Every check is counted in the {@code healthram.attestation} metric by platform and result,
 * so that the share of failures can be watched in monitor mode before enforcing.
 */
@Slf4j
@Service
public class AttestationServiceImpl implements AttestationService {

  static final String METRIC = "healthram.attestation";
  private static final int CHALLENGE_BYTES = 32;

  private final AttestationProperties settings;
  private final AttestationChallengeRepository challenges;
  private final AppAttestKeyRepository appleKeys;
  private final AppAttestVerifier apple;
  private final Map<DevicePlatform, PlatformVerifier> verifiers =
      new EnumMap<>(DevicePlatform.class);
  private final RateLimitGuard rateLimitGuard;
  private final SecurityAuditLogger auditLogger;
  private final MeterRegistry meters;
  private final TransactionTemplate transactions;
  private final Clock clock;

  AttestationServiceImpl(
      AttestationProperties settings,
      AttestationChallengeRepository challenges,
      AppAttestKeyRepository appleKeys,
      AppAttestVerifier apple,
      List<PlatformVerifier> platformVerifiers,
      RateLimitGuard rateLimitGuard,
      SecurityAuditLogger auditLogger,
      MeterRegistry meters,
      TransactionTemplate transactions,
      Clock clock) {
    this.settings = settings;
    this.challenges = challenges;
    this.appleKeys = appleKeys;
    this.apple = apple;
    platformVerifiers.forEach(v -> verifiers.put(v.platform(), v));
    this.rateLimitGuard = rateLimitGuard;
    this.auditLogger = auditLogger;
    this.meters = meters;
    this.transactions = transactions;
    this.clock = clock;
    log.info(
        "App attestation: mode={}, android={}, ios={}, web={}",
        settings.mode(),
        configured(DevicePlatform.ANDROID),
        configured(DevicePlatform.IOS),
        configured(DevicePlatform.WEB));
  }

  /** {@inheritDoc} */
  @Override
  public AttestationChallengeResponse challenge(ClientContext client) {
    rateLimitGuard.perClientIp("attest-challenge", settings.maxChallengesPerIpPerHour(), client);
    var challenge = SecureTokens.randomToken(CHALLENGE_BYTES);
    challenges.save(challenge, settings.challengeTtl());
    return new AttestationChallengeResponse(
        challenge, clock.instant().plus(settings.challengeTtl()));
  }

  /** {@inheritDoc} */
  @Override
  public void registerAppleKey(AppAttestKeyRequest request, ClientContext client) {
    rateLimitGuard.perClientIp("attest-challenge", settings.maxChallengesPerIpPerHour(), client);
    if (!apple.isConfigured()) {
      throw refused(DevicePlatform.IOS, "not_configured", null, client);
    }
    if (!challenges.consume(request.challenge())) {
      throw refused(DevicePlatform.IOS, "challenge", null, client);
    }
    AppAttestVerifier.AttestedKey key;
    try {
      key = apple.attest(request.keyId(), request.attestation(), request.challenge());
    } catch (AppAttestVerifier.InvalidAttestation e) {
      throw refused(DevicePlatform.IOS, "apple_" + e.getMessage(), null, client);
    }
    transactions.executeWithoutResult(
        tx -> {
          // A key is attested once; the same key sent again is already known.
          if (!appleKeys.existsById(key.keyId())) {
            appleKeys.save(
                AppAttestKey.create(
                    key.keyId(),
                    key.publicKey(),
                    key.development(),
                    key.receipt(),
                    clock.instant()));
          }
        });
    count(DevicePlatform.IOS, "registered");
    auditLogger.record(
        SecurityEvent.APP_ATTEST_KEY_REGISTERED,
        null,
        client,
        key.development() ? "development" : "production");
  }

  /** {@inheritDoc} */
  @Override
  public void check(AttestationRequest attestation, String mobileE164, ClientContext client) {
    if (settings.mode() == AttestationMode.OFF) {
      return;
    }
    if (attestation == null) {
      decide(null, AttestationVerdict.failed("missing"), mobileE164, client);
      return;
    }
    var platform = attestation.platform();
    var verifier = verifiers.get(platform);
    AttestationVerdict verdict;
    if (verifier == null || !verifier.isConfigured()) {
      verdict = AttestationVerdict.failed("not_configured");
    } else if (!challenges.consume(attestation.challenge())) {
      verdict = AttestationVerdict.failed("challenge");
    } else {
      verdict =
          verifier.verify(
              attestation,
              new AttestationBinding(attestation.challenge(), mobileE164),
              client == null ? null : client.ipAddress());
    }
    decide(platform, verdict, mobileE164, client);
  }

  private void decide(
      DevicePlatform platform,
      AttestationVerdict verdict,
      String mobileE164,
      ClientContext client) {
    switch (verdict.result()) {
      case PASSED -> count(platform, "passed");
      case UNAVAILABLE -> {
        // Google or Cloudflare is down: let the request through (the rate limits still apply)
        // rather than stop every patient from signing in. Alert on this metric.
        count(platform, verdict.reason());
        log.warn(
            "App attestation could not be checked: platform={} reason={} mobile={}",
            platform,
            verdict.reason(),
            PhoneNumbers.mask(mobileE164));
      }
      case FAILED -> {
        if (settings.mode() == AttestationMode.ENFORCE) {
          throw refused(platform, verdict.reason(), mobileE164, client);
        }
        count(platform, verdict.reason());
        auditLogger.record(
            SecurityEvent.ATTESTATION_FAILED,
            null,
            PhoneNumbers.mask(mobileE164),
            client,
            "monitor " + platform + " " + verdict.reason());
      }
    }
  }

  private HealthRamException refused(
      DevicePlatform platform, String reason, String mobileE164, ClientContext client) {
    count(platform, reason);
    auditLogger.record(
        SecurityEvent.ATTESTATION_FAILED,
        null,
        mobileE164 == null ? null : PhoneNumbers.mask(mobileE164),
        client,
        "refused " + platform + " " + reason);
    return new HealthRamException(ErrorCode.APP_NOT_VERIFIED);
  }

  private void count(DevicePlatform platform, String result) {
    meters
        .counter(
            METRIC,
            "platform",
            platform == null ? "none" : platform.name().toLowerCase(),
            "result",
            result,
            "mode",
            settings.mode().name().toLowerCase())
        .increment();
  }

  private boolean configured(DevicePlatform platform) {
    var verifier = verifiers.get(platform);
    return verifier != null && verifier.isConfigured();
  }
}
