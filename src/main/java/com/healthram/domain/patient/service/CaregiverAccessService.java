/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.patient.dto.response.CaregiverResponse;

/**
 * "Caregiver access" on screen 5.5: who else may act for the patient, and withdrawing it.
 *
 * <p>Rules: the list and withdrawing someone else need the own login or MANAGE_CONSENT; any
 * caregiver may withdraw their own access. The patient's own login cannot be withdrawn here, and
 * the last account able to manage a patient without a login of their own cannot leave.
 */
public interface CaregiverAccessService {

  /**
   * Lists the accounts, other than the patient's own login, that may act for the patient.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the caregivers, by name
   */
  List<CaregiverResponse> list(UUID accountId, UUID patientId);

  /**
   * Withdraws an account's access. Recorded with who withdrew it, when and why.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param caregiverAccountId the account whose access ends; may be the signed-in one
   * @param reason why; optional
   */
  void withdraw(UUID accountId, UUID patientId, UUID caregiverAccountId, String reason);
}
