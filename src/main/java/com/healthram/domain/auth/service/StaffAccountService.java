/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.model.NewStaffAccount;
import com.healthram.domain.auth.model.StaffAccountView;
import com.healthram.domain.auth.model.StaffSearch;

/**
 * Staff accounts ({@code identity.user_account} of the workforce realm) and their roles. This is
 * the auth domain's public API for the admin console and the pharmacy portal.
 *
 * <p>Callers decide <em>who</em> may manage <em>which</em> roles (an administrator manages
 * HealthRam roles, a pharmacy owner their own pharmacy's roles). This service enforces what holds
 * for everyone:
 *
 * <ul>
 *   <li>nobody changes their own account or roles;
 *   <li>the {@code admin} role is never granted or revoked through the API, only through the
 *       audited break-glass procedure;
 *   <li>every change is audited, and ending access (disable, reset, role revoked) ends the
 *       account's sessions at once;
 *   <li>nobody ever sees a password: new staff and staff whose access was reset get a one-time
 *       invitation link, sent after the change is committed.
 * </ul>
 *
 * <p>Methods join the caller's transaction, so a caller can create an account and its own records
 * (for example a pharmacist registration) atomically.
 */
public interface StaffAccountService {

  /**
   * Creates a pending staff account with its roles and sends the invitation.
   *
   * @param account the account to create
   * @param actor who creates it
   * @param client the client
   * @return the new account
   * @throws HealthRamException with {@code STAFF_ACCOUNT_EXISTS} or {@code ROLE_NOT_MANAGEABLE}
   */
  StaffAccountView create(NewStaffAccount account, AuthenticatedUser actor, ClientContext client);

  /**
   * Returns a staff account.
   *
   * @param userId the account
   * @return the account
   * @throws HealthRamException with {@code ACCOUNT_NOT_FOUND} if it is not a live staff account
   */
  StaffAccountView get(UUID userId);

  /**
   * Returns several staff accounts; unknown ids are left out.
   *
   * @param userIds the accounts
   * @return the accounts by id
   */
  Map<UUID, StaffAccountView> getAll(Collection<UUID> userIds);

  /**
   * Lists staff accounts.
   *
   * @param search the filters
   * @param pageable the page; sorted by name unless the caller sorts
   * @return one page
   */
  Page<StaffAccountView> search(StaffSearch search, Pageable pageable);

  /**
   * Grants a role.
   *
   * @param userId the account
   * @param grant the role, with its pharmacy for pharmacy roles
   * @param actor who grants it
   * @param client the client
   * @return the account afterwards; unchanged if it already held the role
   */
  StaffAccountView grantRole(
      UUID userId, RoleGrant grant, AuthenticatedUser actor, ClientContext client);

  /**
   * Revokes a role and ends the account's sessions, so the change applies at once.
   *
   * @param userId the account
   * @param grant the role, with its pharmacy for pharmacy roles
   * @param actor who revokes it
   * @param client the client
   * @return the account afterwards
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} if the account does not hold it
   */
  StaffAccountView revokeRole(
      UUID userId, RoleGrant grant, AuthenticatedUser actor, ClientContext client);

  /**
   * Disables an account: it cannot sign in, its sessions end and its invitation link stops working.
   *
   * @param userId the account
   * @param reason why, for the audit trail
   * @param actor who disables it
   * @param client the client
   * @return the account afterwards
   * @throws HealthRamException with {@code ACCOUNT_STATE_CONFLICT} if already disabled
   */
  StaffAccountView disable(
      UUID userId, String reason, AuthenticatedUser actor, ClientContext client);

  /**
   * Re-enables a disabled account.
   *
   * @param userId the account
   * @param actor who enables it
   * @param client the client
   * @return the account afterwards
   * @throws HealthRamException with {@code ACCOUNT_STATE_CONFLICT} if it is not disabled
   */
  StaffAccountView enable(UUID userId, AuthenticatedUser actor, ClientContext client);

  /**
   * Resets access after a lost phone or forgotten password: revokes the password and authenticator,
   * ends every session, and sends a new invitation link.
   *
   * @param userId the account
   * @param actor who resets it
   * @param client the client
   * @return the account afterwards
   * @throws HealthRamException with {@code ACCOUNT_STATE_CONFLICT} if the account is disabled
   */
  StaffAccountView resetAccess(UUID userId, AuthenticatedUser actor, ClientContext client);

  /**
   * Sends a new invitation link to an account that has not set its password yet; the previous link
   * stops working.
   *
   * @param userId the account
   * @param actor who asks for it
   * @param client the client
   * @return the account afterwards
   * @throws HealthRamException with {@code ACCOUNT_STATE_CONFLICT} if the account already has a
   *     password or is disabled
   */
  StaffAccountView resendInvitation(UUID userId, AuthenticatedUser actor, ClientContext client);
}
