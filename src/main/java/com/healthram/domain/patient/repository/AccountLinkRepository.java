/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.AccountLink;

/** Reads and writes {@code patient.account_link}. */
public interface AccountLinkRepository extends JpaRepository<AccountLink, UUID> {

  /**
   * Reports whether an account already has its own patient profile.
   *
   * @param accountId the consumer account
   * @return {@code true} if a live {@code self} link exists
   */
  boolean existsByAccountIdAndIsSelfTrueAndRevokedAtIsNull(UUID accountId);

  /**
   * Lists the live links to a patient.
   *
   * @param patientId the patient
   * @return the links not withdrawn
   */
  List<AccountLink> findByPatientIdAndRevokedAtIsNull(UUID patientId);
}
