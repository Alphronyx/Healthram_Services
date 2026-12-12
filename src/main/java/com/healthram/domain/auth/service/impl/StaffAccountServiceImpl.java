/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.time.Clock;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.criteria.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.UriComponentsBuilder;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Realm;
import com.healthram.common.security.Role;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.util.SecureTokens;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.config.AuthProperties;
import com.healthram.domain.auth.entity.UserAccount;
import com.healthram.domain.auth.entity.UserRole;
import com.healthram.domain.auth.enums.AccountStatus;
import com.healthram.domain.auth.enums.CredentialKind;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.model.NewStaffAccount;
import com.healthram.domain.auth.model.StaffAccountView;
import com.healthram.domain.auth.model.StaffSearch;
import com.healthram.domain.auth.repository.CredentialRepository;
import com.healthram.domain.auth.repository.StaffInvitationRepository;
import com.healthram.domain.auth.repository.UserAccountRepository;
import com.healthram.domain.auth.repository.UserRoleRepository;
import com.healthram.domain.auth.service.SecurityAuditLogger;
import com.healthram.domain.auth.service.SessionService;
import com.healthram.domain.auth.service.StaffAccountService;
import com.healthram.domain.notification.service.StaffInvitationSender;
import com.healthram.domain.notification.service.StaffInvitationSender.StaffInvitation;

import lombok.RequiredArgsConstructor;

/** Staff accounts, roles and invitations; see {@link StaffAccountService} for the rules. */
@Service
@RequiredArgsConstructor
@Transactional
public class StaffAccountServiceImpl implements StaffAccountService {

  private static final Logger LOG = LoggerFactory.getLogger(StaffAccountServiceImpl.class);
  private static final int INVITATION_TOKEN_BYTES = 32;
  private static final String DEFAULT_LANGUAGE = "en";
  private static final Sort DEFAULT_SORT = Sort.by("displayName").ascending();

  private final UserAccountRepository accounts;
  private final UserRoleRepository userRoles;
  private final CredentialRepository credentials;
  private final StaffInvitationRepository invitations;
  private final StaffInvitationSender invitationSender;
  private final SessionService sessionService;
  private final SecurityAuditLogger auditLogger;
  private final AuthProperties authProperties;
  private final Clock clock;

  // ── Create ──────────────────────────────────────────────────────────────

  /** {@inheritDoc} */
  @Override
  public StaffAccountView create(
      NewStaffAccount request, AuthenticatedUser actor, ClientContext client) {
    request.roles().forEach(StaffAccountServiceImpl::requireManageable);
    if (accounts.existsByEmailOrMobile(Realm.WORKFORCE, request.email(), request.mobileE164())) {
      throw new HealthRamException(ErrorCode.STAFF_ACCOUNT_EXISTS);
    }
    UserAccount account;
    try {
      account =
          accounts.saveAndFlush(
              UserAccount.newWorkforce(
                  request.email(),
                  request.mobileE164(),
                  request.displayName(),
                  accounts.isActiveLanguage(request.languageCode())
                      ? request.languageCode()
                      : DEFAULT_LANGUAGE));
      for (var grant : request.roles()) {
        userRoles.save(UserRole.grant(account.getId(), grant, actor.userId()));
      }
      userRoles.flush();
    } catch (DataIntegrityViolationException e) {
      // Another request created the same e-mail or mobile number at the same moment.
      throw new HealthRamException(ErrorCode.STAFF_ACCOUNT_EXISTS);
    }
    auditLogger.record(
        SecurityEvent.ACCOUNT_CREATED,
        account.getId(),
        client,
        by(actor) + " roles=" + claims(request.roles()));
    sendInvitationAfterCommit(account, false, client);
    return view(account, true);
  }

  // ── Read ────────────────────────────────────────────────────────────────

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public StaffAccountView get(UUID userId) {
    return view(load(userId), invitations.isPending(userId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Map<UUID, StaffAccountView> getAll(Collection<UUID> userIds) {
    if (userIds.isEmpty()) {
      return Map.of();
    }
    var found =
        accounts.findAllById(userIds).stream().filter(UserAccount::isLiveWorkforce).toList();
    return views(found).stream()
        .collect(Collectors.toUnmodifiableMap(StaffAccountView::id, Function.identity()));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Page<StaffAccountView> search(StaffSearch search, Pageable pageable) {
    var page =
        pageable.getSort().isSorted()
            ? pageable
            : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), DEFAULT_SORT);
    var result = accounts.findAll(matching(search), page);
    var byId =
        views(result.getContent()).stream()
            .collect(Collectors.toMap(StaffAccountView::id, Function.identity()));
    return result.map(account -> byId.get(account.getId()));
  }

  // ── Roles ───────────────────────────────────────────────────────────────

  /** {@inheritDoc} */
  @Override
  public StaffAccountView grantRole(
      UUID userId, RoleGrant grant, AuthenticatedUser actor, ClientContext client) {
    requireNotSelf(userId, actor);
    requireManageable(grant);
    if (grant.role().realm() != Realm.WORKFORCE) {
      throw new HealthRamException(ErrorCode.ROLE_NOT_MANAGEABLE);
    }
    var account = load(userId);
    if (account.getStatus() == AccountStatus.DISABLED) {
      throw new HealthRamException(ErrorCode.ACCOUNT_STATE_CONFLICT);
    }
    if (liveGrant(userId, grant) == null) {
      userRoles.saveAndFlush(UserRole.grant(userId, grant, actor.userId()));
      auditLogger.record(
          SecurityEvent.ROLE_GRANTED, userId, client, by(actor) + " role=" + grant.toClaim());
    }
    return view(account, invitations.isPending(userId));
  }

  /** {@inheritDoc} */
  @Override
  public StaffAccountView revokeRole(
      UUID userId, RoleGrant grant, AuthenticatedUser actor, ClientContext client) {
    requireNotSelf(userId, actor);
    requireManageable(grant);
    var account = load(userId);
    var live = liveGrant(userId, grant);
    if (live == null) {
      throw new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND);
    }
    live.revoke(clock.instant());
    userRoles.flush();
    sessionService.revokeAll(userId, null, "role_revoked", client);
    auditLogger.record(
        SecurityEvent.ROLE_REVOKED, userId, client, by(actor) + " role=" + grant.toClaim());
    return view(account, invitations.isPending(userId));
  }

  // ── Status ──────────────────────────────────────────────────────────────

  /** {@inheritDoc} */
  @Override
  public StaffAccountView disable(
      UUID userId, String reason, AuthenticatedUser actor, ClientContext client) {
    requireNotSelf(userId, actor);
    var account = load(userId);
    try {
      account.disable();
    } catch (IllegalStateException e) {
      throw new HealthRamException(ErrorCode.ACCOUNT_STATE_CONFLICT);
    }
    accounts.flush();
    sessionService.revokeAll(userId, null, "account_disabled", client);
    afterCommit(() -> invitations.revoke(userId));
    auditLogger.record(
        SecurityEvent.ACCOUNT_DISABLED, userId, client, by(actor) + " reason=" + reason);
    return view(account, false);
  }

  /** {@inheritDoc} */
  @Override
  public StaffAccountView enable(UUID userId, AuthenticatedUser actor, ClientContext client) {
    requireNotSelf(userId, actor);
    var account = load(userId);
    try {
      account.enable(hasLive(userId, CredentialKind.TOTP));
    } catch (IllegalStateException e) {
      throw new HealthRamException(ErrorCode.ACCOUNT_STATE_CONFLICT);
    }
    accounts.flush();
    auditLogger.record(SecurityEvent.ACCOUNT_ENABLED, userId, client, by(actor));
    return view(account, invitations.isPending(userId));
  }

  /** {@inheritDoc} */
  @Override
  public StaffAccountView resetAccess(UUID userId, AuthenticatedUser actor, ClientContext client) {
    requireNotSelf(userId, actor);
    var account = load(userId);
    try {
      account.resetToPending();
    } catch (IllegalStateException e) {
      throw new HealthRamException(ErrorCode.ACCOUNT_STATE_CONFLICT);
    }
    var now = clock.instant();
    // Pending first, then the authenticator: the deferred check runs at commit either way.
    credentials.findByUserIdAndRevokedAtIsNull(userId).forEach(c -> c.revoke(now));
    credentials.flush();
    accounts.flush();
    sessionService.revokeAll(userId, null, "access_reset", client);
    auditLogger.record(SecurityEvent.ACCESS_RESET, userId, client, by(actor));
    sendInvitationAfterCommit(account, true, client);
    return view(account, true);
  }

  /** {@inheritDoc} */
  @Override
  public StaffAccountView resendInvitation(
      UUID userId, AuthenticatedUser actor, ClientContext client) {
    requireNotSelf(userId, actor);
    var account = load(userId);
    if (account.getStatus() == AccountStatus.DISABLED || hasLive(userId, CredentialKind.PASSWORD)) {
      throw new HealthRamException(ErrorCode.ACCOUNT_STATE_CONFLICT);
    }
    sendInvitationAfterCommit(account, false, client);
    return view(account, true);
  }

  // ── Invitations ─────────────────────────────────────────────────────────

  /**
   * Issues the link and e-mails it once the transaction has committed, so a rolled-back change
   * never sends a working link. A failed e-mail does not undo the change: the link stays valid and
   * can be sent again.
   */
  private void sendInvitationAfterCommit(UserAccount account, boolean reset, ClientContext client) {
    var settings = authProperties.invitation();
    var userId = account.getId();
    var email = account.getEmail();
    var name = account.getDisplayName();
    afterCommit(
        () -> {
          var token = SecureTokens.randomToken(INVITATION_TOKEN_BYTES);
          invitations.issue(token, userId, settings.ttl());
          var link =
              UriComponentsBuilder.fromUriString(settings.acceptUrl())
                  .queryParam("token", token)
                  .build()
                  .toUri();
          try {
            invitationSender.send(
                new StaffInvitation(
                    email, name, link, clock.instant().plus(settings.ttl()), reset));
            auditLogger.record(
                SecurityEvent.INVITATION_SENT, userId, client, reset ? "access reset" : "new");
          } catch (RuntimeException e) {
            LOG.error("Invitation e-mail for account {} could not be sent", userId, e);
          }
        });
  }

  private static void afterCommit(Runnable action) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      action.run();
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            action.run();
          }
        });
  }

  // ── Rules ───────────────────────────────────────────────────────────────

  private static void requireManageable(RoleGrant grant) {
    // The admin role is granted and revoked only through the audited break-glass procedure.
    if (grant.role() == Role.ADMIN) {
      throw new HealthRamException(ErrorCode.ROLE_NOT_MANAGEABLE);
    }
  }

  private static void requireNotSelf(UUID userId, AuthenticatedUser actor) {
    if (userId.equals(actor.userId())) {
      throw new HealthRamException(ErrorCode.SELF_MANAGEMENT_FORBIDDEN);
    }
  }

  private UserAccount load(UUID userId) {
    return accounts
        .findById(userId)
        .filter(UserAccount::isLiveWorkforce)
        .orElseThrow(() -> new HealthRamException(ErrorCode.ACCOUNT_NOT_FOUND));
  }

  private UserRole liveGrant(UUID userId, RoleGrant grant) {
    return userRoles.findByUserIdAndRevokedAtIsNull(userId).stream()
        .filter(role -> role.toGrant().filter(grant::equals).isPresent())
        .findFirst()
        .orElse(null);
  }

  private boolean hasLive(UUID userId, CredentialKind kind) {
    return credentials.findByUserIdAndKindAndRevokedAtIsNull(userId, kind).isPresent();
  }

  private static Specification<UserAccount> matching(StaffSearch search) {
    return (root, query, cb) -> {
      var predicates = new java.util.ArrayList<Predicate>();
      predicates.add(cb.equal(root.get("realm"), Realm.WORKFORCE));
      predicates.add(cb.isNull(root.get("deletedAt")));
      if (search.status() != null) {
        predicates.add(cb.equal(root.get("status"), search.status()));
      }
      if (search.text() != null) {
        var pattern = "%" + search.text().toLowerCase(java.util.Locale.ROOT) + "%";
        predicates.add(
            cb.or(
                cb.like(cb.lower(root.get("displayName")), pattern),
                cb.like(cb.lower(root.get("email")), pattern)));
      }
      if (search.role() != null || search.pharmacyId() != null) {
        var grants = query.subquery(UUID.class);
        var role = grants.from(UserRole.class);
        var conditions = new java.util.ArrayList<Predicate>();
        conditions.add(cb.equal(role.get("userId"), root.get("id")));
        conditions.add(cb.isNull(role.get("revokedAt")));
        if (search.role() != null) {
          conditions.add(cb.equal(role.get("roleCode"), search.role().code()));
        }
        if (search.pharmacyId() != null) {
          conditions.add(cb.equal(role.get("pharmacyId"), search.pharmacyId()));
        }
        grants.select(role.get("userId")).where(conditions.toArray(Predicate[]::new));
        predicates.add(cb.exists(grants));
      }
      return cb.and(predicates.toArray(Predicate[]::new));
    };
  }

  // ── Views ───────────────────────────────────────────────────────────────

  private StaffAccountView view(UserAccount account, boolean invitationPending) {
    var grants = new HashSet<RoleGrant>();
    userRoles
        .findByUserIdAndRevokedAtIsNull(account.getId())
        .forEach(role -> role.toGrant().ifPresent(grants::add));
    return toView(
        account, grants, hasLive(account.getId(), CredentialKind.TOTP), invitationPending);
  }

  private List<StaffAccountView> views(List<UserAccount> page) {
    var ids = page.stream().map(UserAccount::getId).toList();
    if (ids.isEmpty()) {
      return List.of();
    }
    Map<UUID, Set<RoleGrant>> grants =
        userRoles.findByUserIdInAndRevokedAtIsNull(ids).stream()
            .flatMap(role -> role.toGrant().map(g -> Map.entry(role.getUserId(), g)).stream())
            .collect(
                Collectors.groupingBy(
                    Map.Entry::getKey,
                    Collectors.mapping(Map.Entry::getValue, Collectors.toSet())));
    var enrolled = Set.copyOf(credentials.findUsersWithLive(ids, CredentialKind.TOTP));
    return page.stream()
        .map(
            account ->
                toView(
                    account,
                    grants.getOrDefault(account.getId(), Set.of()),
                    enrolled.contains(account.getId()),
                    invitations.isPending(account.getId())))
        .toList();
  }

  private static StaffAccountView toView(
      UserAccount account, Set<RoleGrant> grants, boolean enrolled, boolean invitationPending) {
    return new StaffAccountView(
        account.getId(),
        account.getEmail(),
        account.getMobileE164(),
        account.getDisplayName(),
        account.getStatus(),
        grants,
        enrolled,
        invitationPending,
        account.getLastLoginAt(),
        account.getCreatedAt());
  }

  private static String by(AuthenticatedUser actor) {
    return "by=" + actor.userId();
  }

  private static String claims(Set<RoleGrant> grants) {
    return grants.stream().map(RoleGrant::toClaim).sorted().toList().toString();
  }
}
