/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.AccountPatientAccess;

/** Reads the view {@code patient.v_account_patient_access}. */
public interface AccountPatientAccessRepository
    extends JpaRepository<AccountPatientAccess, AccountPatientAccess.Key> {

  /**
   * Lists the patients an account may reach, its own patient record first.
   *
   * @param accountId the consumer account
   * @return the access rows
   */
  List<AccountPatientAccess> findByAccountIdOrderByIsSelfDescPatientNameAsc(UUID accountId);

  /**
   * Reports whether an account may reach any patient.
   *
   * @param accountId the consumer account
   * @return {@code true} if at least one live link exists
   */
  boolean existsByAccountId(UUID accountId);
}
