/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import com.healthram.domain.auth.dto.request.AcceptInvitationRequest;
import com.healthram.domain.auth.dto.request.ChangePasswordRequest;
import com.healthram.domain.auth.dto.request.StaffLoginRequest;
import com.healthram.domain.auth.dto.request.StaffMfaVerifyRequest;
import com.healthram.domain.auth.dto.response.MfaChallengeResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;
import com.healthram.domain.auth.entity.Credential;
import com.healthram.domain.auth.entity.UserAccount;
import com.healthram.domain.auth.enums.AccountStatus;
import com.healthram.domain.auth.enums.CredentialKind;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.model.MfaChallenge;
import com.healthram.domain.auth.repository.CredentialRepository;
import com.healthram.domain.auth.repository.LoginEventRepository;
import com.healthram.domain.auth.repository.MfaChallengeRepository;
import com.healthram.domain.auth.repository.StaffInvitationRepository;
import com.healthram.domain.auth.repository.UserAccountRepository;
import com.healthram.domain.auth.service.PasswordPolicy;
import com.healthram.domain.auth.service.RateLimitGuard;
import com.healthram.domain.auth.service.SecretCipher;
import com.healthram.domain.auth.service.SecurityAuditLogger;
import com.healthram.domain.auth.service.SessionService;
import com.healthram.domain.auth.service.StaffAuthService;
import com.healthram.domain.auth.service.Totp;

/**
 * {@link StaffAuthService}: e-mail and password, then a code from an authenticator app (TOTP, RFC
 * 6238).
 *
 * <ul>
 *   <li>Unknown e-mail, wrong password and locked-out account give the same answer, after the same
 *       amount of hashing work, so that they cannot be told apart.
 *   <li>Lockout: {@code healthram.auth.login.max-failed-attempts} wrong passwords within {@code
 *       lockout} (counted in {@code identity.login_event}, since the last sign-in) block password
 *       sign-in for that period.
 *   <li>First sign-in of a {@code pending} account sets up the authenticator: the code that
 *       confirms it stores the TOTP credential and activates the account in one transaction, as the
 *       database requires.
 *   <li>A TOTP code is accepted once: its time step is stored in the credential's {@code
 *       last_used_at} with a conditional update.
 *   <li>Password hashes in an older format (bcrypt) are replaced with Argon2id at sign-in.
 * </ul>
 */
@Service
public class StaffAuthServiceImpl implements StaffAuthService {

  private static final Logger LOG = LoggerFactory.getLogger(StaffAuthServiceImpl.class);
  private static final int CHALLENGE_ID_BYTES = 32;

  private final UserAccountRepository accountRepository;
  private final CredentialRepository credentialRepository;
  private final LoginEventRepository loginEventRepository;
  private final MfaChallengeRepository mfaChallenges;
  private final StaffInvitationRepository invitations;
  private final SessionService sessionService;
  private final PasswordEncoder passwordEncoder;
  private final PasswordPolicy passwordPolicy;
  private final SecretCipher secretCipher;
  private final RateLimitGuard rateLimitGuard;
  private final SecurityAuditLogger auditLogger;
  private final AuthProperties authProperties;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;
  private final String dummyHash;

  /**
   * Creates the service.
   *
   * @param accountRepository accounts
   * @param credentialRepository credentials
   * @param loginEventRepository login events, for the lockout
   * @param mfaChallenges pending MFA challenges
   * @param invitations staff invitation links
   * @param sessionService sessions
   * @param passwordEncoder the password encoder
   * @param passwordPolicy the password policy
   * @param secretCipher encrypts TOTP seeds
   * @param rateLimitGuard per-IP limits
   * @param auditLogger the security audit log
   * @param authProperties the auth settings
   * @param transactionTemplate transactions
   * @param clock the clock
   */
  public StaffAuthServiceImpl(
      UserAccountRepository accountRepository,
      CredentialRepository credentialRepository,
      LoginEventRepository loginEventRepository,
      MfaChallengeRepository mfaChallenges,
      StaffInvitationRepository invitations,
      SessionService sessionService,
      PasswordEncoder passwordEncoder,
      PasswordPolicy passwordPolicy,
      SecretCipher secretCipher,
      RateLimitGuard rateLimitGuard,
      SecurityAuditLogger auditLogger,
      AuthProperties authProperties,
      TransactionTemplate transactionTemplate,
      Clock clock) {
    this.accountRepository = accountRepository;
    this.credentialRepository = credentialRepository;
    this.loginEventRepository = loginEventRepository;
    this.mfaChallenges = mfaChallenges;
    this.invitations = invitations;
    this.sessionService = sessionService;
    this.passwordEncoder = passwordEncoder;
    this.passwordPolicy = passwordPolicy;
    this.secretCipher = secretCipher;
    this.rateLimitGuard = rateLimitGuard;
    this.auditLogger = auditLogger;
    this.authProperties = authProperties;
    this.transactionTemplate = transactionTemplate;
    this.clock = clock;
    // Checked against when there is no real hash, so that every answer costs the same.
    this.dummyHash = passwordEncoder.encode(SecureTokens.randomToken(16));
  }

  /** {@inheritDoc} */
  @Override
  public MfaChallengeResponse login(StaffLoginRequest request, ClientContext client) {
    rateLimitGuard.perClientIp(
        "staff-login", authProperties.login().maxAttemptsPerIpPerHour(), client);
    var now = clock.instant();
    var account = accountRepository.findByEmail(Realm.WORKFORCE, request.email().trim());
    var password =
        account.flatMap(
            a ->
                credentialRepository.findByUserIdAndKindAndRevokedAtIsNull(
                    a.getId(), CredentialKind.PASSWORD));
    if (account.isEmpty() || password.isEmpty()) {
      passwordEncoder.matches(request.password(), dummyHash);
      auditLogger.record(
          SecurityEvent.LOGIN_FAILED,
          account.map(UserAccount::getId).orElse(null),
          client,
          "unknown account or no password");
      throw new HealthRamException(ErrorCode.INVALID_CREDENTIALS);
    }
    var user = account.get();
    if (isLockedOut(user, now)) {
      passwordEncoder.matches(request.password(), dummyHash);
      auditLogger.record(
          SecurityEvent.ACCOUNT_LOCKED, user.getId(), client, "too many wrong passwords");
      throw new HealthRamException(ErrorCode.INVALID_CREDENTIALS);
    }
    if (!matches(request.password(), password.get(), user.getId())) {
      auditLogger.record(SecurityEvent.LOGIN_FAILED, user.getId(), client, "wrong password");
      throw new HealthRamException(ErrorCode.INVALID_CREDENTIALS);
    }
    if (!user.canSignIn()) {
      auditLogger.record(
          SecurityEvent.LOGIN_FAILED, user.getId(), client, "account " + user.getStatus());
      throw new HealthRamException(
          user.getStatus() == AccountStatus.DISABLED
              ? ErrorCode.ACCOUNT_DISABLED
              : ErrorCode.ACCOUNT_NOT_ACTIVE);
    }
    upgradeHashIfNeeded(password.get(), request.password());

    var response = issueChallenge(user, now);
    auditLogger.record(
        SecurityEvent.MFA_CHALLENGE_ISSUED, user.getId(), client, response.step().name());
    return response;
  }

  /** {@inheritDoc} */
  @Override
  public MfaChallengeResponse acceptInvitation(
      AcceptInvitationRequest request, ClientContext client) {
    rateLimitGuard.perClientIp(
        "staff-invitation", authProperties.invitation().maxAcceptsPerIpPerHour(), client);
    var account =
        invitations
            .peek(request.token())
            .flatMap(accountRepository::findById)
            .filter(a -> a.isLiveWorkforce() && a.getStatus() == AccountStatus.PENDING);
    if (account.isEmpty()) {
      auditLogger.record(SecurityEvent.INVITATION_REJECTED, null, client, "unknown or used link");
      throw new HealthRamException(ErrorCode.INVITATION_INVALID);
    }
    var user = account.get();
    // Check the password before using up the link, so a weak password can be retried.
    passwordPolicy.validate(request.password(), user.getEmail());
    var consumed = invitations.consume(request.token());
    if (consumed.filter(user.getId()::equals).isEmpty()) {
      throw new HealthRamException(ErrorCode.INVITATION_INVALID);
    }
    var now = clock.instant();
    var hash = passwordEncoder.encode(request.password());
    transactionTemplate.executeWithoutResult(
        tx -> {
          credentialRepository
              .findByUserIdAndKindAndRevokedAtIsNull(user.getId(), CredentialKind.PASSWORD)
              .ifPresent(old -> old.revoke(now));
          credentialRepository.flush();
          credentialRepository.save(Credential.hashed(user.getId(), CredentialKind.PASSWORD, hash));
        });
    auditLogger.record(SecurityEvent.INVITATION_ACCEPTED, user.getId(), client, null);
    var response = issueChallenge(user, now);
    auditLogger.record(
        SecurityEvent.MFA_CHALLENGE_ISSUED, user.getId(), client, response.step().name());
    return response;
  }

  /** {@inheritDoc} */
  @Override
  public TokenResponse verifyMfa(StaffMfaVerifyRequest request, ClientContext client) {
    rateLimitGuard.perClientIp(
        "staff-mfa", authProperties.login().maxAttemptsPerIpPerHour(), client);
    var challengeId = request.challengeId();
    var challenge =
        mfaChallenges
            .find(challengeId)
            .orElseThrow(() -> new HealthRamException(ErrorCode.MFA_CHALLENGE_INVALID));
    var now = clock.instant();
    var account = accountRepository.findById(challenge.accountId()).filter(UserAccount::canSignIn);
    if (account.isEmpty()) {
      mfaChallenges.consume(challengeId);
      throw new HealthRamException(ErrorCode.ACCOUNT_DISABLED);
    }
    var userId = account.get().getId();

    Credential totp = null;
    byte[] secret;
    if (challenge.enrolment()) {
      secret = decrypt(challenge.pendingSecret(), userId);
    } else {
      totp =
          credentialRepository
              .findByUserIdAndKindAndRevokedAtIsNull(userId, CredentialKind.TOTP)
              .orElseThrow(() -> new HealthRamException(ErrorCode.MFA_CHALLENGE_INVALID));
      secret = decrypt(totp.getSecretEncrypted(), userId);
    }
    long lastUsedStep =
        totp == null || totp.getLastUsedAt() == null ? -1 : Totp.stepAt(totp.getLastUsedAt());
    var step = Totp.verify(secret, request.code(), now, lastUsedStep);
    if (step.isEmpty()) {
      throw wrongCode(challengeId, userId, client);
    }
    if (!mfaChallenges.consume(challengeId)) {
      // Another request with this challenge finished first.
      throw new HealthRamException(ErrorCode.MFA_CHALLENGE_INVALID);
    }

    var stepStart = Totp.stepStart(step.getAsLong());
    var totpId = totp == null ? null : totp.getId();
    var device = request.device() == null ? null : request.device().toDeviceInfo();
    var tokens =
        transactionTemplate.execute(
            tx -> {
              if (challenge.enrolment()) {
                credentialRepository.save(
                    Credential.totp(userId, challenge.pendingSecret(), stepStart));
              } else if (credentialRepository.markTotpStepUsed(totpId, stepStart) == 0) {
                throw new HealthRamException(ErrorCode.INVALID_MFA_CODE);
              }
              var user = accountRepository.findById(userId).orElseThrow();
              if (challenge.enrolment()) {
                user.activate();
              }
              user.recordSignIn(now);
              return sessionService.start(userId, Realm.WORKFORCE, device, client);
            });
    if (challenge.enrolment()) {
      auditLogger.record(SecurityEvent.MFA_ENROLLED, userId, client, null);
    }
    auditLogger.record(SecurityEvent.LOGIN_SUCCEEDED, userId, client, "pwd+totp");
    return TokenResponse.from(tokens, now);
  }

  /** {@inheritDoc} */
  @Override
  public void changePassword(
      AuthenticatedUser user, ChangePasswordRequest request, ClientContext client) {
    if (user.realm() != Realm.WORKFORCE) {
      throw new HealthRamException(ErrorCode.ACCESS_DENIED);
    }
    var credential =
        credentialRepository
            .findByUserIdAndKindAndRevokedAtIsNull(user.userId(), CredentialKind.PASSWORD)
            .orElseThrow(() -> new HealthRamException(ErrorCode.INVALID_CREDENTIALS));
    if (!matches(request.currentPassword(), credential, user.userId())) {
      auditLogger.record(
          SecurityEvent.LOGIN_FAILED, user.userId(), client, "wrong current password");
      throw new HealthRamException(ErrorCode.INVALID_CREDENTIALS);
    }
    var account =
        accountRepository
            .findById(user.userId())
            .orElseThrow(() -> new HealthRamException(ErrorCode.ACCOUNT_NOT_FOUND));
    passwordPolicy.validate(request.newPassword(), account.getEmail());
    var newHash = passwordEncoder.encode(request.newPassword());
    transactionTemplate.executeWithoutResult(
        tx -> credentialRepository.findById(credential.getId()).orElseThrow().replaceHash(newHash));
    sessionService.revokeAll(
        user.userId(), UUID.fromString(user.sessionId()), "password_changed", client);
    auditLogger.record(SecurityEvent.PASSWORD_CHANGED, user.userId(), client, null);
  }

  private MfaChallengeResponse issueChallenge(UserAccount user, Instant now) {
    var challengeId = SecureTokens.randomToken(CHALLENGE_ID_BYTES);
    var ttl = authProperties.totp().challengeTtl();
    var hasTotp =
        credentialRepository
            .findByUserIdAndKindAndRevokedAtIsNull(user.getId(), CredentialKind.TOTP)
            .isPresent();
    if (hasTotp) {
      mfaChallenges.save(challengeId, new MfaChallenge(user.getId(), false, null), ttl);
      return new MfaChallengeResponse(
          challengeId, MfaChallengeResponse.Step.TOTP, now.plus(ttl), null);
    }
    if (user.getStatus() != AccountStatus.PENDING) {
      // The database refuses an active staff account without TOTP; this means a manual change.
      throw new HealthRamException(
          ErrorCode.INTERNAL_ERROR, "Active staff account " + user.getId() + " has no TOTP");
    }
    var secret = Totp.newSecret();
    mfaChallenges.save(
        challengeId, new MfaChallenge(user.getId(), true, secretCipher.encrypt(secret)), ttl);
    var enrolment =
        new MfaChallengeResponse.Enrolment(
            Totp.toBase32(secret),
            Totp.otpauthUri(authProperties.totp().issuer(), user.getEmail(), secret));
    return new MfaChallengeResponse(
        challengeId, MfaChallengeResponse.Step.TOTP_ENROLMENT, now.plus(ttl), enrolment);
  }

  private HealthRamException wrongCode(String challengeId, UUID userId, ClientContext client) {
    auditLogger.record(SecurityEvent.MFA_FAILED, userId, client, null);
    var failures = mfaChallenges.countFailure(challengeId);
    if (failures < 0 || failures >= authProperties.totp().maxAttempts()) {
      mfaChallenges.consume(challengeId);
      return new HealthRamException(ErrorCode.MFA_CHALLENGE_INVALID);
    }
    return new HealthRamException(ErrorCode.INVALID_MFA_CODE);
  }

  private boolean isLockedOut(UserAccount user, Instant now) {
    var since = now.minus(authProperties.login().lockout());
    if (user.getLastLoginAt() != null && user.getLastLoginAt().isAfter(since)) {
      since = user.getLastLoginAt();
    }
    var failures =
        loginEventRepository.countByUserIdAndEventAndOccurredAtAfter(
            user.getId(), SecurityEvent.LOGIN_FAILED.loginEvent(), since);
    return failures >= authProperties.login().maxFailedAttempts();
  }

  private boolean matches(String raw, Credential credential, UUID userId) {
    try {
      return passwordEncoder.matches(raw, credential.getSecretHash());
    } catch (IllegalArgumentException e) {
      LOG.warn("Password hash of account {} is in an unsupported format", userId);
      return false;
    }
  }

  private void upgradeHashIfNeeded(Credential credential, String raw) {
    if (passwordEncoder.upgradeEncoding(credential.getSecretHash())) {
      var newHash = passwordEncoder.encode(raw);
      transactionTemplate.executeWithoutResult(
          tx ->
              credentialRepository.findById(credential.getId()).orElseThrow().replaceHash(newHash));
    }
  }

  private byte[] decrypt(byte[] encrypted, UUID userId) {
    try {
      return secretCipher.decrypt(encrypted);
    } catch (IllegalStateException e) {
      throw new HealthRamException(
          ErrorCode.INTERNAL_ERROR,
          "TOTP seed of account "
              + userId
              + " cannot be decrypted: wrong healthram.auth.totp.encryption-key, or a placeholder"
              + " seed (see dev/dev_staff_credentials.sql)");
    }
  }
}
