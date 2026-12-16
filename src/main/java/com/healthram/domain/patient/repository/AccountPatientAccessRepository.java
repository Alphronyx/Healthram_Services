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

  /**
   * Reports whether the account has a live link to its own profile.
   *
   * @param accountId the consumer account
   * @return {@code true} if it has its own profile
   */
  boolean existsByAccountIdAndIsSelfTrue(UUID accountId);

  /**
   * Lists the other accounts that may act for a patient: caregivers and family (5.1, 5.5).
   *
   * @param patientId the patient
   * @return the live links that are not the patient's own login, by account name
   */
  List<AccountPatientAccess> findByPatientIdAndIsSelfFalseOrderByAccountNameAsc(UUID patientId);
}
