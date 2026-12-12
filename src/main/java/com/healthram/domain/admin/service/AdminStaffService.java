/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.response.PageResponse;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Role;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.admin.dto.request.CreateStaffRequest;
import com.healthram.domain.admin.dto.request.GrantRoleRequest;
import com.healthram.domain.admin.dto.response.StaffResponse;
import com.healthram.domain.auth.model.StaffSearch;

/**
 * Staff administration in the admin console (users and roles).
 *
 * <p>An administrator manages HealthRam's own roles: {@code PHARMACIST}, {@code SUPPORT}, {@code
 * OPS}, {@code FINANCE} and {@code COMPLIANCE}. Pharmacy roles belong to each pharmacy's team
 * screen, and the {@code ADMIN} role only to the break-glass procedure. An administrator may
 * disable, enable or reset any staff account except their own.
 */
public interface AdminStaffService {

  /**
   * Creates a HealthRam staff member and sends their invitation.
   *
   * @param request the person and their roles
   * @param actor the administrator
   * @param client the client
   * @return the new account
   * @throws HealthRamException with {@code ROLE_NOT_MANAGEABLE}, {@code
   *     PHARMACIST_REGISTRATION_REQUIRED}, {@code STAFF_ACCOUNT_EXISTS} or {@code
   *     DUPLICATE_RESOURCE}
   */
  StaffResponse create(CreateStaffRequest request, AuthenticatedUser actor, ClientContext client);

  /**
   * Lists staff accounts.
   *
   * @param search the filters
   * @param page the page, from 0
   * @param size the page size, at most {@link PageResponse#MAX_SIZE}
   * @return one page, sorted by name
   */
  PageResponse<StaffResponse> search(StaffSearch search, int page, int size);

  /**
   * Returns a staff account with its pharmacist registration.
   *
   * @param userId the account
   * @return the account
   */
  StaffResponse get(UUID userId);

  /**
   * Grants a HealthRam role.
   *
   * @param userId the account
   * @param request the role
   * @param actor the administrator
   * @param client the client
   * @return the account afterwards
   */
  StaffResponse grantRole(
      UUID userId, GrantRoleRequest request, AuthenticatedUser actor, ClientContext client);

  /**
   * Revokes a HealthRam role; the account's sessions end.
   *
   * @param userId the account
   * @param role the role
   * @param actor the administrator
   * @param client the client
   * @return the account afterwards
   */
  StaffResponse revokeRole(UUID userId, Role role, AuthenticatedUser actor, ClientContext client);

  /**
   * Disables an account.
   *
   * @param userId the account
   * @param reason why
   * @param actor the administrator
   * @param client the client
   * @return the account afterwards
   */
  StaffResponse disable(UUID userId, String reason, AuthenticatedUser actor, ClientContext client);

  /**
   * Re-enables an account.
   *
   * @param userId the account
   * @param actor the administrator
   * @param client the client
   * @return the account afterwards
   */
  StaffResponse enable(UUID userId, AuthenticatedUser actor, ClientContext client);

  /**
   * Resets an account's password and authenticator and sends a new invitation.
   *
   * @param userId the account
   * @param actor the administrator
   * @param client the client
   * @return the account afterwards
   */
  StaffResponse resetAccess(UUID userId, AuthenticatedUser actor, ClientContext client);

  /**
   * Sends a new invitation to an account that has not set its password yet.
   *
   * @param userId the account
   * @param actor the administrator
   * @param client the client
   * @return the account afterwards
   */
  StaffResponse resendInvitation(UUID userId, AuthenticatedUser actor, ClientContext client);
}
