/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Realm;
import com.healthram.common.util.SecureTokens;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.config.AuthProperties;
import com.healthram.domain.auth.dto.request.DeviceChallengeRequest;
import com.healthram.domain.auth.dto.request.DeviceSignInRequest;
import com.healthram.domain.auth.dto.request.EnableDeviceSignInRequest;
import com.healthram.domain.auth.dto.response.DeviceChallengeResponse;
import com.healthram.domain.auth.dto.response.DeviceSignInPolicyResponse;
import com.healthram.domain.auth.dto.response.DeviceSignInResponse;
import com.healthram.domain.auth.dto.response.NextStep;
import com.healthram.domain.auth.dto.response.TokenResponse;
import com.healthram.domain.auth.entity.Device;
import com.healthram.domain.auth.entity.DeviceSignIn;
import com.healthram.domain.auth.entity.UserSession;
import com.healthram.domain.auth.enums.AuthMethod;
import com.healthram.domain.auth.enums.DeviceSignInMethod;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.model.IssuedTokens;
import com.healthram.domain.auth.repository.DeviceChallengeRepository;
import com.healthram.domain.auth.repository.DeviceChallengeRepository.Challenge;
import com.healthram.domain.auth.repository.DeviceRepository;
import com.healthram.domain.auth.repository.DeviceSignInRepository;
import com.healthram.domain.auth.repository.UserAccountRepository;
import com.healthram.domain.auth.repository.UserSessionRepository;
import com.healthram.domain.auth.service.DeviceKeys;
import com.healthram.domain.auth.service.DeviceSignInService;
import com.healthram.domain.auth.service.KeyedHasher;
import com.healthram.domain.auth.service.PinPolicy;
import com.healthram.domain.auth.service.RateLimitGuard;
import com.healthram.domain.auth.service.SecurityAuditLogger;
import com.healthram.domain.auth.service.SessionService;
import com.healthram.domain.patient.service.PatientAccessService;

import lombok.RequiredArgsConstructor;

/**
 * {@link DeviceSignInService} over {@code identity.device_sign_in}, with challenges in Redis.
 *
 * <ul>
 *   <li><b>Two factors.</b> A PIN sign-in needs the PIN (something you know) and a signature from
 *       the phone's hardware key (something you have). A fingerprint sign-in needs a signature from
 *       a key the phone releases only after the fingerprint or face check.
 *   <li><b>No offline guessing.</b> The PIN is checked here, never on the phone; it is stored as
 *       Argon2id over an HMAC with a server key, so a database copy alone cannot be guessed either.
 *   <li><b>Counted failures.</b> Each wrong PIN or bad signature is counted under a row lock; after
 *       {@code max-failed-attempts} the set-up is revoked and the phone needs an OTP.
 *   <li><b>No replay.</b> A challenge is random, short-lived and deleted when read.
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class DeviceSignInServiceImpl implements DeviceSignInService {

  private static final String RATE_LIMIT_ACTION = "device-sign-in";
  private static final String CHALLENGE_PREFIX = "healthram-sign-in:v1:";
  private static final int CHALLENGE_BYTES = 32;
  private static final int CHALLENGE_ID_BYTES = 16;

  private final DeviceSignInRepository deviceSignIns;
  private final DeviceChallengeRepository challenges;
  private final DeviceRepository deviceRepository;
  private final UserSessionRepository sessionRepository;
  private final UserAccountRepository accountRepository;
  private final SessionService sessionService;
  private final PatientAccessService patientAccessService;
  private final PasswordEncoder passwordEncoder;
  private final KeyedHasher keyedHasher;
  private final RateLimitGuard rateLimitGuard;
  private final SecurityAuditLogger auditLogger;
  private final AuthProperties authProperties;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  /** The outcome of a sign-in, decided inside the transaction and acted on after it. */
  private sealed interface Attempt {
    record SignedIn(IssuedTokens tokens) implements Attempt {}

    record Failed(UUID userId, int attemptsLeft) implements Attempt {}

    record Unavailable() implements Attempt {}

    record Disabled() implements Attempt {}
  }

  /** {@inheritDoc} */
  @Override
  public DeviceSignInPolicyResponse policy() {
    var settings = authProperties.deviceSignIn();
    return new DeviceSignInPolicyResponse(
        settings.pinLength(), settings.maxFailedAttempts(), settings.lifetime().toDays());
  }

  /** {@inheritDoc} */
  @Override
  public DeviceSignInResponse enable(
      AuthenticatedUser user, EnableDeviceSignInRequest request, ClientContext client) {
    if (!user.isConsumer()) {
      throw new HealthRamException(ErrorCode.ACCESS_DENIED);
    }
    var settings = authProperties.deviceSignIn();
    if (!PinPolicy.isAcceptable(request.pin(), settings.pinLength())) {
      throw new HealthRamException(ErrorCode.WEAK_PIN, settings.pinLength());
    }
    var deviceKey = publicKey(request.deviceKey());
    var biometricKey = request.biometricKey() == null ? null : publicKey(request.biometricKey());
    if (biometricKey != null && Arrays.equals(deviceKey, biometricKey)) {
      throw new HealthRamException(
          ErrorCode.VALIDATION_FAILED, "the biometric key must be a separate key pair");
    }
    // Argon2id takes tens of milliseconds: hash before the transaction opens.
    var pinHash = passwordEncoder.encode(keyedHasher.hash(request.pin()));
    var now = clock.instant();
    var created =
        transactionTemplate.execute(
            tx -> {
              var session = recentOtpSession(user, now);
              deviceSignIns.revokeForDevice(session.getDeviceId(), "replaced", now);
              deviceRepository.findById(session.getDeviceId()).ifPresent(Device::trust);
              return deviceSignIns.save(
                  DeviceSignIn.create(
                      user.userId(),
                      session.getDeviceId(),
                      deviceKey,
                      pinHash,
                      biometricKey,
                      now,
                      now.plus(settings.lifetime())));
            });
    auditLogger.record(
        SecurityEvent.DEVICE_SIGN_IN_ENABLED,
        user.userId(),
        client,
        biometricKey == null ? "pin" : "pin+biometric");
    return new DeviceSignInResponse(created.getId(), created.getExpiresAt(), biometricKey != null);
  }

  /** {@inheritDoc} */
  @Override
  public void disable(AuthenticatedUser user, ClientContext client) {
    var now = clock.instant();
    Integer revoked =
        transactionTemplate.execute(
            tx ->
                session(user)
                    .map(UserSession::getDeviceId)
                    .map(deviceId -> deviceSignIns.revokeForDevice(deviceId, "turned_off", now))
                    .orElse(0));
    if (revoked != null && revoked > 0) {
      auditLogger.record(SecurityEvent.DEVICE_SIGN_IN_DISABLED, user.userId(), client, null);
    }
  }

  /** {@inheritDoc} */
  @Override
  public DeviceChallengeResponse challenge(DeviceChallengeRequest request, ClientContext client) {
    var settings = authProperties.deviceSignIn();
    rateLimitGuard.perClientIp(RATE_LIMIT_ACTION, settings.maxAttemptsPerIpPerHour(), client);
    var now = clock.instant();
    var usable =
        deviceSignIns
            .findById(request.deviceSignInId())
            .filter(signIn -> signIn.isUsable(now))
            .isPresent();
    if (!usable) {
      throw new HealthRamException(ErrorCode.DEVICE_SIGN_IN_UNAVAILABLE);
    }
    var challengeId = SecureTokens.randomToken(CHALLENGE_ID_BYTES);
    var text = CHALLENGE_PREFIX + SecureTokens.randomToken(CHALLENGE_BYTES);
    challenges.save(
        challengeId, new Challenge(request.deviceSignInId(), text), settings.challengeTtl());
    return new DeviceChallengeResponse(challengeId, text, now.plus(settings.challengeTtl()));
  }

  /** {@inheritDoc} */
  @Override
  public TokenResponse signIn(DeviceSignInRequest request, ClientContext client) {
    var settings = authProperties.deviceSignIn();
    rateLimitGuard.perClientIp(RATE_LIMIT_ACTION, settings.maxAttemptsPerIpPerHour(), client);
    var pinMethod = request.method() == DeviceSignInMethod.PIN;
    if (pinMethod != (request.pin() != null)) {
      throw new HealthRamException(
          ErrorCode.VALIDATION_FAILED, "pin is required for PIN sign-in and only for it");
    }
    var challenge =
        challenges
            .take(request.challengeId())
            .filter(c -> c.deviceSignInId().equals(request.deviceSignInId()))
            .orElseThrow(() -> new HealthRamException(ErrorCode.DEVICE_CHALLENGE_INVALID));
    var now = clock.instant();
    Attempt attempt = transactionTemplate.execute(tx -> attempt(request, challenge, now, client));
    return switch (attempt) {
      case Attempt.SignedIn signedIn -> signedIn(signedIn.tokens(), request.method(), client, now);
      case Attempt.Failed failed -> throw failure(failed, client);
      case Attempt.Unavailable unavailable ->
          throw new HealthRamException(ErrorCode.DEVICE_SIGN_IN_UNAVAILABLE);
      case Attempt.Disabled disabled -> throw new HealthRamException(ErrorCode.ACCOUNT_DISABLED);
    };
  }

  private Attempt attempt(
      DeviceSignInRequest request, Challenge challenge, Instant now, ClientContext client) {
    var found = deviceSignIns.findForUpdate(request.deviceSignInId());
    if (found.isEmpty() || !found.get().isUsable(now)) {
      return new Attempt.Unavailable();
    }
    var signIn = found.get();
    var account = accountRepository.findById(signIn.getUserId());
    if (account.isEmpty()
        || account.get().getRealm() != Realm.CONSUMER
        || !account.get().canSignIn()) {
      return new Attempt.Disabled();
    }
    var pinMethod = request.method() == DeviceSignInMethod.PIN;
    var key = pinMethod ? signIn.getDeviceKey() : signIn.getBiometricKey();
    if (key == null) {
      // Fingerprint sign-in was never turned on for this phone: not an attack, nothing to count.
      return new Attempt.Unavailable();
    }
    // Every check runs, so a failure takes as long whichever part failed.
    var samePhone =
        deviceRepository
            .findById(signIn.getDeviceId())
            .map(
                device ->
                    SecureTokens.constantTimeEquals(
                        device.getFingerprintHash(),
                        SecureTokens.sha256Hex(request.device().installationId())))
            .orElse(false);
    var signed = DeviceKeys.verify(key, challenge.text(), request.signature());
    var pinMatches =
        !pinMethod || passwordEncoder.matches(keyedHasher.hash(request.pin()), signIn.getPinHash());
    if (!(samePhone && signed && pinMatches)) {
      var left = signIn.failed(authProperties.deviceSignIn().maxFailedAttempts(), now);
      return new Attempt.Failed(signIn.getUserId(), left);
    }
    signIn.succeeded(now);
    account.get().recordSignIn(now);
    var tokens =
        sessionService.start(
            signIn.getUserId(),
            Realm.CONSUMER,
            request.device().toDeviceInfo(),
            pinMethod ? AuthMethod.PIN : AuthMethod.BIOMETRIC,
            client);
    return new Attempt.SignedIn(tokens);
  }

  private TokenResponse signedIn(
      IssuedTokens tokens, DeviceSignInMethod method, ClientContext client, Instant now) {
    var userId = tokens.subject().userId();
    auditLogger.record(
        SecurityEvent.LOGIN_SUCCEEDED, userId, client, method.name().toLowerCase(Locale.ROOT));
    var nextStep =
        patientAccessService.hasLinkedPatients(userId) ? NextStep.HOME : NextStep.ONBOARDING;
    return TokenResponse.from(tokens, now, false, nextStep);
  }

  private HealthRamException failure(Attempt.Failed failed, ClientContext client) {
    if (failed.attemptsLeft() == 0) {
      auditLogger.record(
          SecurityEvent.DEVICE_SIGN_IN_LOCKED, failed.userId(), client, "OTP sign-in needed");
      return new HealthRamException(ErrorCode.DEVICE_SIGN_IN_UNAVAILABLE);
    }
    auditLogger.record(
        SecurityEvent.DEVICE_SIGN_IN_FAILED,
        failed.userId(),
        client,
        failed.attemptsLeft() + " attempt(s) left");
    return new HealthRamException(ErrorCode.DEVICE_SIGN_IN_FAILED, failed.attemptsLeft())
        .withDetail("attemptsLeft", failed.attemptsLeft());
  }

  /** The caller's session, if it is a recent OTP sign-in from an identified phone. */
  private UserSession recentOtpSession(AuthenticatedUser user, Instant now) {
    var session =
        session(user)
            .filter(s -> s.isUsable(now))
            .orElseThrow(() -> new HealthRamException(ErrorCode.AUTHENTICATION_REQUIRED));
    var recent =
        session.authMethodOr(AuthMethod.OTP) == AuthMethod.OTP
            && session
                .getIssuedAt()
                .plus(authProperties.deviceSignIn().enableWithin())
                .isAfter(now);
    if (!recent) {
      throw new HealthRamException(ErrorCode.RECENT_SIGN_IN_REQUIRED);
    }
    if (session.getDeviceId() == null) {
      throw new HealthRamException(
          ErrorCode.VALIDATION_FAILED, "sign in with an OTP and a device first");
    }
    return session;
  }

  private Optional<UserSession> session(AuthenticatedUser user) {
    try {
      return sessionRepository
          .findById(UUID.fromString(user.sessionId()))
          .filter(s -> s.getUserId().equals(user.userId()));
    } catch (IllegalArgumentException | NullPointerException e) {
      return Optional.empty();
    }
  }

  private static byte[] publicKey(String base64) {
    return DeviceKeys.parse(base64)
        .orElseThrow(
            () ->
                new HealthRamException(
                    ErrorCode.VALIDATION_FAILED, "not an EC P-256 public key in Base64"));
  }
}
