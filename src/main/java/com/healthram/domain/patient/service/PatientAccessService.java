/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.patient.dto.response.LinkedPatientResponse;

/**
 * Which patients a consumer account may act for. The rule lives in the database view {@code
 * patient.v_account_patient_access}; this service only reads it.
 */
public interface PatientAccessService {

  /**
   * Lists the patients an account may act for, its own record first.
   *
   * @param accountId the consumer account
   * @return the patients; empty for a new account or a staff account
   */
  List<LinkedPatientResponse> linkedPatients(UUID accountId);

  /**
   * Reports whether an account may act for any patient; a new account may not, and goes to
   * onboarding.
   *
   * @param accountId the consumer account
   * @return {@code true} if at least one patient is linked
   */
  boolean hasLinkedPatients(UUID accountId);

  /**
   * Reports whether the account has its own patient profile ("Myself"), and not only family members
   * it manages.
   *
   * @param accountId the consumer account
   * @return {@code true} if it has its own profile
   */
  boolean hasOwnProfile(UUID accountId);
}
