/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.service.impl;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.response.PageResponse;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Role;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.admin.dto.request.CreateStaffRequest;
import com.healthram.domain.admin.dto.request.GrantRoleRequest;
import com.healthram.domain.admin.dto.response.StaffResponse;
import com.healthram.domain.admin.service.AdminStaffService;
import com.healthram.domain.auth.model.NewStaffAccount;
import com.healthram.domain.auth.model.StaffAccountView;
import com.healthram.domain.auth.model.StaffSearch;
import com.healthram.domain.auth.service.StaffAccountService;
import com.healthram.domain.pharmacy.dto.request.PharmacistRegistrationRequest;
import com.healthram.domain.pharmacy.service.PharmacistRegistry;

import lombok.RequiredArgsConstructor;

/** Staff administration; see {@link AdminStaffService} for the rules. */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminStaffServiceImpl implements AdminStaffService {

  /** The roles an administrator grants and revokes. */
  static final Set<Role> HEALTHRAM_ROLES =
      EnumSet.of(Role.PHARMACIST, Role.SUPPORT, Role.OPS, Role.FINANCE, Role.COMPLIANCE);

  private static final String DEFAULT_LANGUAGE = "en";

  private final StaffAccountService staffAccounts;
  private final PharmacistRegistry pharmacistRegistry;

  /** {@inheritDoc} */
  @Override
  public StaffResponse create(
      CreateStaffRequest request, AuthenticatedUser actor, ClientContext client) {
    request.roles().forEach(AdminStaffServiceImpl::requireManageable);
    var pharmacist = request.roles().contains(Role.PHARMACIST);
    if (pharmacist && request.registration() == null) {
      throw new HealthRamException(ErrorCode.PHARMACIST_REGISTRATION_REQUIRED);
    }
    var fullName = request.fullName().strip();
    var account =
        staffAccounts.create(
            new NewStaffAccount(
                request.email().strip(),
                mobile(request.mobileNumber()),
                fullName,
                language(request.language()),
                request.roles().stream().map(RoleGrant::of).collect(Collectors.toSet())),
            actor,
            client);
    if (pharmacist) {
      pharmacistRegistry.register(account.id(), null, fullName, request.registration());
    }
    return withRegistration(account);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<StaffResponse> search(StaffSearch search, int page, int size) {
    var pageable = PageRequest.of(Math.max(page, 0), PageResponse.clampSize(size));
    return PageResponse.of(
        staffAccounts.search(search, pageable), view -> StaffResponse.from(view, null));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public StaffResponse get(UUID userId) {
    return withRegistration(staffAccounts.get(userId));
  }

  /** {@inheritDoc} */
  @Override
  public StaffResponse grantRole(
      UUID userId, GrantRoleRequest request, AuthenticatedUser actor, ClientContext client) {
    var role = request.role();
    requireManageable(role);
    if (role == Role.PHARMACIST) {
      var account = staffAccounts.get(userId);
      if (pharmacistRegistry.find(userId).isEmpty()) {
        registerPharmacist(account, request.registration());
      }
    }
    return withRegistration(staffAccounts.grantRole(userId, RoleGrant.of(role), actor, client));
  }

  /** {@inheritDoc} */
  @Override
  public StaffResponse revokeRole(
      UUID userId, Role role, AuthenticatedUser actor, ClientContext client) {
    requireManageable(role);
    return withRegistration(staffAccounts.revokeRole(userId, RoleGrant.of(role), actor, client));
  }

  /** {@inheritDoc} */
  @Override
  public StaffResponse disable(
      UUID userId, String reason, AuthenticatedUser actor, ClientContext client) {
    return withRegistration(staffAccounts.disable(userId, reason.strip(), actor, client));
  }

  /** {@inheritDoc} */
  @Override
  public StaffResponse enable(UUID userId, AuthenticatedUser actor, ClientContext client) {
    return withRegistration(staffAccounts.enable(userId, actor, client));
  }

  /** {@inheritDoc} */
  @Override
  public StaffResponse resetAccess(UUID userId, AuthenticatedUser actor, ClientContext client) {
    return withRegistration(staffAccounts.resetAccess(userId, actor, client));
  }

  /** {@inheritDoc} */
  @Override
  public StaffResponse resendInvitation(
      UUID userId, AuthenticatedUser actor, ClientContext client) {
    return withRegistration(staffAccounts.resendInvitation(userId, actor, client));
  }

  private void registerPharmacist(
      StaffAccountView account, PharmacistRegistrationRequest registration) {
    if (registration == null) {
      throw new HealthRamException(ErrorCode.PHARMACIST_REGISTRATION_REQUIRED);
    }
    pharmacistRegistry.register(account.id(), null, account.displayName(), registration);
  }

  private StaffResponse withRegistration(StaffAccountView account) {
    return StaffResponse.from(account, pharmacistRegistry.find(account.id()).orElse(null));
  }

  private static void requireManageable(Role role) {
    if (!HEALTHRAM_ROLES.contains(role)) {
      throw new HealthRamException(ErrorCode.ROLE_NOT_MANAGEABLE);
    }
  }

  private static String mobile(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    return PhoneNumbers.normalize(raw)
        .orElseThrow(() -> new HealthRamException(ErrorCode.VALIDATION_FAILED));
  }

  private static String language(String code) {
    return code == null || code.isBlank() ? DEFAULT_LANGUAGE : code;
  }
}
