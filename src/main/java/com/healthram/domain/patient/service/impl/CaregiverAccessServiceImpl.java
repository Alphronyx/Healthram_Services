/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.dto.response.CaregiverResponse;
import com.healthram.domain.patient.entity.AccountLink;
import com.healthram.domain.patient.entity.AccountPatientAccess;
import com.healthram.domain.patient.enums.LinkScope;
import com.healthram.domain.patient.repository.AccountLinkRepository;
import com.healthram.domain.patient.repository.AccountPatientAccessRepository;
import com.healthram.domain.patient.service.CaregiverAccessService;

import lombok.RequiredArgsConstructor;

/** Implements {@link CaregiverAccessService}. */
@Service
@RequiredArgsConstructor
@Transactional
public class CaregiverAccessServiceImpl implements CaregiverAccessService {

  /** Any live link at all: enough to withdraw one's own access. */
  private static final EnumSet<LinkScope> ANY = EnumSet.allOf(LinkScope.class);

  private final PatientAccessGuard guard;
  private final AccountLinkRepository links;
  private final AccountPatientAccessRepository access;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public List<CaregiverResponse> list(UUID accountId, UUID patientId) {
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_CONSENTS);
    Map<UUID, AccountLink> byAccount =
        links.findByPatientIdAndRevokedAtIsNull(patientId).stream()
            .collect(Collectors.toMap(AccountLink::getAccountId, Function.identity()));
    return access.findByPatientIdAndIsSelfFalseOrderByAccountNameAsc(patientId).stream()
        .map(other -> toResponse(other, byAccount.get(other.getAccountId()), accountId))
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  public void withdraw(UUID accountId, UUID patientId, UUID caregiverAccountId, String reason) {
    var caller = guard.require(accountId, patientId, ANY);
    if (!caregiverAccountId.equals(accountId)
        && !PatientAccessGuard.allows(caller, PatientAccessGuard.MANAGE_CONSENTS)) {
      throw new HealthRamException(ErrorCode.ACCESS_DENIED, "withdraw another caregiver");
    }
    // Locked: two caregivers leaving at once must not both pass the last-manager check.
    guard.patientForUpdate(patientId);
    var live = links.findByPatientIdAndRevokedAtIsNull(patientId);
    var target =
        live.stream()
            .filter(link -> link.getAccountId().equals(caregiverAccountId) && !link.isSelf())
            .findFirst()
            .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
    var someoneStillManages =
        live.stream()
            .filter(link -> link != target)
            .anyMatch(link -> link.isSelf() || link.scope().contains(LinkScope.MANAGE_CONSENT));
    if (!someoneStillManages) {
      throw new HealthRamException(ErrorCode.LAST_MANAGER_LINK);
    }
    target.revoke(
        accountId, reason == null || reason.isBlank() ? null : reason.strip(), clock.instant());
    links.saveAndFlush(target);
  }

  private static CaregiverResponse toResponse(
      AccountPatientAccess other, AccountLink link, UUID callerId) {
    return new CaregiverResponse(
        other.getAccountId(),
        other.getAccountName(),
        other.getRelationship(),
        other.scope(),
        link == null ? null : link.getGrantedAt(),
        other.getAccountId().equals(callerId));
  }
}
