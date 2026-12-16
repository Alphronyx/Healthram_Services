/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Realm;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.util.SecureTokens;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.config.AuthProperties;
import com.healthram.domain.auth.entity.Device;
import com.healthram.domain.auth.entity.UserRole;
import com.healthram.domain.auth.entity.UserSession;
import com.healthram.domain.auth.enums.AccountStatus;
import com.healthram.domain.auth.enums.AuthMethod;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.model.DeviceInfo;
import com.healthram.domain.auth.model.IssuedTokens;
import com.healthram.domain.auth.model.SessionView;
import com.healthram.domain.auth.model.TokenSubject;
import com.healthram.domain.auth.repository.DeviceRepository;
import com.healthram.domain.auth.repository.DeviceSignInRepository;
import com.healthram.domain.auth.repository.RetiredRefreshTokenRepository;
import com.healthram.domain.auth.repository.UserAccountRepository;
import com.healthram.domain.auth.repository.UserRoleRepository;
import com.healthram.domain.auth.repository.UserSessionRepository;
import com.healthram.domain.auth.service.AccessTokenService;
import com.healthram.domain.auth.service.SecurityAuditLogger;
import com.healthram.domain.auth.service.SessionService;

import lombok.RequiredArgsConstructor;

/**
 * {@link SessionService} over {@code identity.session}.
 *
 * <p>Refresh tokens are 256-bit random values, stored only as SHA-256 hashes, and replaced on every
 * refresh. Refresh locks the session row, so two concurrent refreshes with one token cannot both
 * succeed. A replaced token that comes back ends its session (refresh-token reuse detection).
 */
@Service
@RequiredArgsConstructor
public class SessionServiceImpl implements SessionService {

  private static final int REFRESH_TOKEN_BYTES = 32;

  private final UserSessionRepository sessionRepository;
  private final DeviceRepository deviceRepository;
  private final DeviceSignInRepository deviceSignIns;
  private final UserRoleRepository userRoleRepository;
  private final UserAccountRepository accountRepository;
  private final RetiredRefreshTokenRepository retiredTokens;
  private final AccessTokenService accessTokenService;
  private final AuthProperties authProperties;
  private final SecurityAuditLogger auditLogger;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  /** The outcome of a refresh, decided inside the transaction and acted on after it. */
  private sealed interface Refresh {
    record Refreshed(IssuedTokens tokens) implements Refresh {}

    record Reused(UUID sessionId, UUID userId) implements Refresh {}

    record Invalid() implements Refresh {}
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public IssuedTokens start(
      UUID userId, Realm realm, DeviceInfo device, AuthMethod method, ClientContext client) {
    var now = clock.instant();
    var deviceId = device == null ? null : registerDevice(userId, device, now).getId();
    return begin(userId, realm, deviceId, authProperties.sessionPolicy(realm), method, now);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public IssuedTokens startNotKept(UUID userId, ClientContext client) {
    return begin(
        userId,
        Realm.CONSUMER,
        null,
        authProperties.sessionNotKept(),
        AuthMethod.OTP,
        clock.instant());
  }

  private IssuedTokens begin(
      UUID userId,
      Realm realm,
      UUID deviceId,
      AuthProperties.SessionPolicy policy,
      AuthMethod method,
      Instant now) {
    var refreshToken = SecureTokens.randomToken(REFRESH_TOKEN_BYTES);
    var session =
        sessionRepository.save(
            UserSession.start(
                userId,
                deviceId,
                SecureTokens.sha256Hex(refreshToken),
                now,
                policy.idleTimeout(),
                policy.absoluteTimeout(),
                method));
    return issue(session, realm, refreshToken);
  }

  /** {@inheritDoc} */
  @Override
  public IssuedTokens refresh(String refreshToken, ClientContext client) {
    var presentedHash = SecureTokens.sha256Hex(refreshToken);
    var now = clock.instant();
    Refresh outcome = transactionTemplate.execute(tx -> rotate(presentedHash, now));
    return switch (outcome) {
      case Refresh.Refreshed refreshed -> {
        auditLogger.record(
            SecurityEvent.TOKEN_REFRESHED, refreshed.tokens().subject().userId(), client, null);
        yield refreshed.tokens();
      }
      case Refresh.Reused reused -> {
        auditLogger.record(
            SecurityEvent.REFRESH_TOKEN_REUSED,
            reused.userId(),
            client,
            "session " + reused.sessionId() + " ended: replaced refresh token presented");
        throw new HealthRamException(ErrorCode.INVALID_REFRESH_TOKEN);
      }
      case Refresh.Invalid invalid -> throw new HealthRamException(ErrorCode.INVALID_REFRESH_TOKEN);
    };
  }

  private Refresh rotate(String presentedHash, Instant now) {
    var current = sessionRepository.findByRefreshTokenHash(presentedHash);
    if (current.isEmpty()) {
      return retiredTokens
          .findSession(presentedHash)
          .flatMap(sessionRepository::findForUpdate)
          .map(
              session -> {
                session.revoke("refresh_token_reused", now);
                return (Refresh) new Refresh.Reused(session.getId(), session.getUserId());
              })
          .orElseGet(Refresh.Invalid::new);
    }
    var session = current.get();
    if (!session.isUsable(now)) {
      return new Refresh.Invalid();
    }
    var account =
        accountRepository
            .findById(session.getUserId())
            .filter(a -> a.getStatus() == AccountStatus.ACTIVE && a.getDeletedAt() == null);
    if (account.isEmpty()) {
      session.revoke("account_inactive", now);
      return new Refresh.Invalid();
    }
    var newToken = SecureTokens.randomToken(REFRESH_TOKEN_BYTES);
    retiredTokens.retire(
        presentedHash, session.getId(), Duration.between(now, session.getExpiresAt()));
    session.rotate(SecureTokens.sha256Hex(newToken), now);
    return new Refresh.Refreshed(issue(session, account.get().getRealm(), newToken));
  }

  /** {@inheritDoc} */
  @Override
  public void logout(AuthenticatedUser user, ClientContext client) {
    var now = clock.instant();
    parse(user.sessionId())
        .ifPresent(
            sessionId ->
                transactionTemplate.executeWithoutResult(
                    tx ->
                        sessionRepository
                            .findForUpdate(sessionId)
                            .filter(s -> s.getUserId().equals(user.userId()))
                            .ifPresent(
                                s -> {
                                  s.revoke("sign_out", now);
                                  forgetDevice(s, "sign_out", now);
                                })));
    auditLogger.record(SecurityEvent.LOGOUT, user.userId(), client, null);
  }

  /** {@inheritDoc} */
  @Override
  public int revokeAll(UUID userId, UUID keepSessionId, String reason, ClientContext client) {
    var now = clock.instant();
    Integer count =
        transactionTemplate.execute(
            tx -> {
              var keepDeviceId =
                  keepSessionId == null
                      ? null
                      : sessionRepository
                          .findById(keepSessionId)
                          .map(UserSession::getDeviceId)
                          .orElse(null);
              deviceSignIns.revokeAllForUser(userId, keepDeviceId, reason, now);
              return sessionRepository.revokeAll(userId, keepSessionId, reason, now);
            });
    if (count != null && count > 0) {
      auditLogger.record(
          SecurityEvent.ALL_SESSIONS_REVOKED, userId, client, count + " session(s): " + reason);
    }
    return count == null ? 0 : count;
  }

  /** {@inheritDoc} */
  @Override
  public void revoke(AuthenticatedUser user, UUID sessionId, ClientContext client) {
    var now = clock.instant();
    Boolean revoked =
        transactionTemplate.execute(
            tx ->
                sessionRepository
                    .findForUpdate(sessionId)
                    .filter(s -> s.getUserId().equals(user.userId()) && s.getRevokedAt() == null)
                    .map(
                        s -> {
                          s.revoke("revoked_by_user", now);
                          forgetDevice(s, "revoked_by_user", now);
                          return true;
                        })
                    .orElse(false));
    if (!Boolean.TRUE.equals(revoked)) {
      throw new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND);
    }
    auditLogger.record(
        SecurityEvent.SESSION_REVOKED, user.userId(), client, "session " + sessionId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public List<SessionView> list(AuthenticatedUser user) {
    var now = clock.instant();
    var sessions =
        sessionRepository.findLive(user.userId(), now).stream()
            .filter(s -> s.isUsable(now))
            .toList();
    Map<UUID, Device> devices = devicesOf(sessions);
    return sessions.stream()
        .map(
            s -> {
              var device = s.getDeviceId() == null ? null : devices.get(s.getDeviceId());
              return new SessionView(
                  s.getId(),
                  device == null ? null : device.getPlatform(),
                  device == null ? null : device.getDeviceLabel(),
                  s.getIssuedAt(),
                  s.getLastSeenAt() != null ? s.getLastSeenAt() : s.getIssuedAt(),
                  s.getExpiresAt());
            })
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public boolean isActive(String sessionId) {
    return parse(sessionId)
        .map(id -> sessionRepository.isLive(id, clock.instant(), AccountStatus.ACTIVE))
        .orElse(false);
  }

  private IssuedTokens issue(UserSession session, Realm realm, String refreshToken) {
    var policy = authProperties.sessionPolicy(realm);
    var subject =
        new TokenSubject(
            session.getUserId(),
            realm,
            liveGrants(session.getUserId()),
            session.getId(),
            session.getIssuedAt(),
            session.authMethodOr(
                realm == Realm.WORKFORCE ? AuthMethod.PASSWORD_TOTP : AuthMethod.OTP));
    var accessToken = accessTokenService.issue(subject, policy.accessTokenTtl());
    return new IssuedTokens(subject, accessToken, refreshToken, session.refreshTokenExpiresAt());
  }

  /** A phone that signs out, or is removed, needs an OTP again: its PIN sign-in ends too. */
  private void forgetDevice(UserSession session, String reason, Instant now) {
    if (session.getDeviceId() != null) {
      deviceSignIns.revokeForDevice(session.getDeviceId(), reason, now);
    }
  }

  private Set<RoleGrant> liveGrants(UUID userId) {
    var grants = new HashSet<RoleGrant>();
    for (UserRole role : userRoleRepository.findByUserIdAndRevokedAtIsNull(userId)) {
      role.toGrant().ifPresent(grants::add);
    }
    return grants;
  }

  private Device registerDevice(UUID userId, DeviceInfo info, Instant now) {
    var fingerprint = SecureTokens.sha256Hex(info.installationId());
    return deviceRepository
        .findFirstByUserIdAndFingerprintHashOrderByLastActiveAtDesc(userId, fingerprint)
        .map(
            device -> {
              device.seenAgain(info.platform(), info.label(), info.pushToken(), now);
              return device;
            })
        .orElseGet(
            () ->
                deviceRepository.save(
                    Device.firstSeen(
                        userId,
                        info.platform(),
                        fingerprint,
                        info.label(),
                        info.pushToken(),
                        now)));
  }

  private Map<UUID, Device> devicesOf(Collection<UserSession> sessions) {
    var ids = sessions.stream().map(UserSession::getDeviceId).filter(Objects::nonNull).toList();
    return ids.isEmpty()
        ? Map.of()
        : deviceRepository.findAllById(ids).stream()
            .collect(Collectors.toMap(Device::getId, Function.identity()));
  }

  private static Optional<UUID> parse(String sessionId) {
    try {
      return Optional.ofNullable(sessionId).map(UUID::fromString);
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
