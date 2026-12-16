/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Realm;
import com.healthram.common.security.Role;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.auth.dto.request.UpdateAccountRequest;
import com.healthram.domain.auth.dto.response.ConsumerContact;
import com.healthram.domain.auth.dto.response.MeResponse;
import com.healthram.domain.auth.entity.UserAccount;
import com.healthram.domain.auth.entity.UserRole;
import com.healthram.domain.auth.repository.UserAccountRepository;
import com.healthram.domain.auth.repository.UserRoleRepository;
import com.healthram.domain.auth.service.AccountService;
import com.healthram.domain.patient.dto.response.LinkedPatientResponse;
import com.healthram.domain.patient.service.PatientAccessService;

import lombok.RequiredArgsConstructor;

/** Reads the caller's account; patients come from the patient domain. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountServiceImpl implements AccountService {

  private final UserAccountRepository accounts;
  private final PatientAccessService patientAccess;
  private final UserRoleRepository userRoles;

  /** {@inheritDoc} */
  @Override
  public MeResponse me(AuthenticatedUser user) {
    UserAccount account =
        accounts
            .findById(user.userId())
            .filter(a -> a.getDeletedAt() == null)
            .orElseThrow(() -> new HealthRamException(ErrorCode.ACCOUNT_NOT_FOUND));
    var roles = user.roles().stream().map(RoleGrant::toClaim).sorted().toList();
    List<LinkedPatientResponse> patients =
        user.isConsumer() ? patientAccess.linkedPatients(account.getId()) : List.of();
    var signInId =
        account.getMobileE164() != null
            ? PhoneNumbers.mask(account.getMobileE164())
            : account.getEmail();
    return new MeResponse(
        account.getId(),
        account.getRealm(),
        account.getDisplayName(),
        signInId,
        account.getLanguageCode(),
        account.getStatus(),
        roles,
        patients);
  }

  /** {@inheritDoc} */
  @Override
  public ConsumerContact consumerContact(UUID accountId) {
    var account = consumer(accountId);
    return new ConsumerContact(account.getId(), account.getMobileE164(), account.getLanguageCode());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void grantConsumerRole(UUID accountId, Role role) {
    if (role.realm() != Realm.CONSUMER) {
      throw new IllegalArgumentException(role + " is not a consumer role");
    }
    var held =
        userRoles.findByUserIdAndRevokedAtIsNull(accountId).stream()
            .anyMatch(grant -> grant.getRoleCode().equals(role.code()));
    if (!held) {
      // Self-service: the account earns the role by creating the profile, nobody grants it.
      userRoles.save(UserRole.grant(accountId, new RoleGrant(role, null), accountId));
    }
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void renameConsumer(UUID accountId, String displayName) {
    consumer(accountId).rename(displayName);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public MeResponse rename(AuthenticatedUser user, UpdateAccountRequest request) {
    var account = consumer(user.userId());
    if (patientAccess.hasOwnProfile(account.getId())) {
      throw new HealthRamException(ErrorCode.ACCOUNT_NAME_FROM_PROFILE);
    }
    account.rename(request.displayName().strip());
    accounts.flush();
    return me(user);
  }

  private UserAccount consumer(UUID accountId) {
    return accounts
        .findById(accountId)
        .filter(a -> a.getRealm() == Realm.CONSUMER && a.getDeletedAt() == null)
        .orElseThrow(() -> new HealthRamException(ErrorCode.ACCOUNT_NOT_FOUND));
  }
}
