/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.domain.patient.dto.response.PatientStatusResponse;

/**
 * Screen 5.11, Account status: suspending and closing an account, and undoing either. Every change
 * is kept in the status history with who made it and why.
 *
 * <ul>
 *   <li>Staff suspend an account that may order (for example a payment or safety issue) and lift
 *       it; the account returns to the status it had.
 *   <li>The account holder closes their own account ("You closed the account"), or a family member
 *       with MANAGE_CONSENT closes the profile of someone who has died ("Close an account"). Either
 *       may reopen it ("Reopen my account"). Records are kept. A suspended account cannot be closed
 *       until staff lift the suspension.
 *   <li>Closing is not deletion: deleting data is a request in Privacy and my data (5.5).
 * </ul>
 */
public interface PatientStatusService {

  /**
   * Checks that {@link #close} would be allowed, without changing anything, so a refusal does not
   * use up the patient's OTP.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   */
  void checkClose(UUID accountId, UUID patientId);

  /**
   * Checks that {@link #reopen} would be allowed, without changing anything.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   */
  void checkReopen(UUID accountId, UUID patientId);

  /**
   * Closes the account. Needs the patient's own login or MANAGE_CONSENT. The caller has already
   * checked the OTP.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param reason why, for example "passed away"
   * @return the new status
   */
  PatientStatusResponse close(UUID accountId, UUID patientId, String reason);

  /**
   * Reopens a closed account; it returns to the status it had. Same access as {@link #close}. The
   * caller has already checked the OTP.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the new status
   */
  PatientStatusResponse reopen(UUID accountId, UUID patientId);

  /**
   * Suspends ordering for an active account. For staff.
   *
   * @param staffId the staff member
   * @param patientId the patient
   * @param reason why
   * @return the new status
   */
  PatientStatusResponse suspend(UUID staffId, UUID patientId, String reason);

  /**
   * Lifts a suspension; the account returns to the status it had. For staff.
   *
   * @param staffId the staff member
   * @param patientId the patient
   * @param reason why
   * @return the new status
   */
  PatientStatusResponse unsuspend(UUID staffId, UUID patientId, String reason);
}
