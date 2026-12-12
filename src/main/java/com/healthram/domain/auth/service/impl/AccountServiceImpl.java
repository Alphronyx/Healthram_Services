/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.auth.dto.response.MeResponse;
import com.healthram.domain.auth.entity.UserAccount;
import com.healthram.domain.auth.repository.UserAccountRepository;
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
}
