/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.entity.AccountPatientAccess;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.enums.LinkScope;
import com.healthram.domain.patient.repository.AccountPatientAccessRepository;
import com.healthram.domain.patient.repository.PatientRepository;

import lombok.RequiredArgsConstructor;

/**
 * The one place that decides whether a consumer account may act for a patient, for every service
 * that reads or changes a patient's record.
 *
 * <p>Not linked and not existing look the same ({@link ErrorCode#RESOURCE_NOT_FOUND}), so patient
 * ids cannot be probed. Linked without the scope is {@link ErrorCode#ACCESS_DENIED}.
 */
@Component
@RequiredArgsConstructor
class PatientAccessGuard {

  /** Reading the health record: allergies, conditions, medicines. */
  static final Set<LinkScope> READ_HEALTH = Set.of(LinkScope.VIEW);

  /**
   * Answering the health questions (1.10, 1.11): decision 1 in the 1.10 design lets the family
   * member who orders answer too.
   */
  static final Set<LinkScope> ANSWER_HEALTH = Set.of(LinkScope.MANAGE_CONSENT, LinkScope.ORDER);

  /** Adding, editing and removing delivery addresses (5.3): whoever may order may. */
  static final Set<LinkScope> MANAGE_ADDRESSES = Set.of(LinkScope.MANAGE_CONSENT, LinkScope.ORDER);

  /** Seeing and changing the patient's consents. */
  static final Set<LinkScope> MANAGE_CONSENTS = Set.of(LinkScope.MANAGE_CONSENT);

  private final AccountPatientAccessRepository access;
  private final PatientRepository patients;

  /**
   * Returns the account's link to the patient if it may act with any of the given scopes; the
   * patient's own login always may.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param anyOf the scopes that are enough on their own; not empty
   * @return the link
   */
  AccountPatientAccess require(UUID accountId, UUID patientId, Set<LinkScope> anyOf) {
    if (anyOf.isEmpty()) {
      throw new IllegalArgumentException("at least one scope");
    }
    var link =
        access
            .findById(new AccountPatientAccess.Key(accountId, patientId))
            .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
    if (!allows(link, anyOf)) {
      throw new HealthRamException(ErrorCode.ACCESS_DENIED, "missing scope " + anyOf);
    }
    return link;
  }

  /**
   * Reports whether a link carries any of the scopes, or is the patient's own.
   *
   * @param link the link
   * @param anyOf the scopes
   * @return {@code true} if allowed
   */
  static boolean allows(AccountPatientAccess link, Set<LinkScope> anyOf) {
    return link.isSelf() || anyOf.stream().anyMatch(link.scope()::contains);
  }

  /**
   * Reads a patient that has not been deleted.
   *
   * @param patientId the patient
   * @return the patient
   */
  Patient patient(UUID patientId) {
    return patients
        .findById(patientId)
        .filter(p -> p.getDeletedAt() == null)
        .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
  }

  /**
   * Reads a patient that has not been deleted and locks it until the transaction ends.
   *
   * @param patientId the patient
   * @return the patient
   */
  Patient patientForUpdate(UUID patientId) {
    return patients
        .findForUpdate(patientId)
        .filter(p -> p.getDeletedAt() == null)
        .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
  }
}
