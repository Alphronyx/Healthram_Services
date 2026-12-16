/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.dto.request.UpdateProfileRequest;
import com.healthram.domain.patient.dto.response.PatientProfileResponse;

/**
 * A patient's profile as the consumer apps show and edit it (screens 5.1, 5.2 and 6.21). Access
 * goes through the account's live link to the patient ({@code patient.v_account_patient_access}).
 */
public interface PatientProfileService {

  /**
   * Returns a patient's profile. Needs scope {@code view}.
   *
   * @param accountId the signed-in consumer account
   * @param patientId the patient
   * @return the profile
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} if the account is not linked to the
   *     patient, or {@code ACCESS_DENIED}
   */
  PatientProfileResponse profile(UUID accountId, UUID patientId);

  /**
   * Changes a patient's details. Allowed on the account's own profile, or with scope {@code
   * manage_consent} (a guardian for a child).
   *
   * @param accountId the signed-in consumer account
   * @param patientId the patient
   * @param changes the fields to change
   * @return the updated profile
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} or {@code ACCESS_DENIED}
   */
  PatientProfileResponse update(UUID accountId, UUID patientId, UpdateProfileRequest changes);
}
