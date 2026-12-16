/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.Set;
import java.util.UUID;

import com.healthram.domain.patient.enums.AccountState;
import com.healthram.domain.patient.enums.EnrollmentStatus;
import com.healthram.domain.patient.enums.LinkScope;
import com.healthram.domain.patient.enums.Relationship;

/**
 * A patient profile just created.
 *
 * @param patientId the patient id
 * @param uhid the HealthRam patient number, for example {@code HR-24890}
 * @param fullName the patient's name
 * @param relationship how the account holder is related to the patient
 * @param scope what the account may do for the patient
 * @param enrollmentStatus {@code PENDING_PHARMACIST}: a pharmacist confirms the health details
 *     after the first upload
 * @param accountState what the patient sees: {@code ACTIVE}, they can upload and order
 * @param deliveryAvailable {@code false} if we do not deliver to the PIN code yet; support has been
 *     told and will call (screen 1.9)
 * @param guardianOnAccount {@code true} if a guardian consented for a patient under 18
 */
public record RegisteredPatientResponse(
    UUID patientId,
    String uhid,
    String fullName,
    Relationship relationship,
    Set<LinkScope> scope,
    EnrollmentStatus enrollmentStatus,
    AccountState accountState,
    boolean deliveryAvailable,
    boolean guardianOnAccount) {

  /** Makes the scope immutable. */
  public RegisteredPatientResponse {
    scope = Set.copyOf(scope);
  }
}
