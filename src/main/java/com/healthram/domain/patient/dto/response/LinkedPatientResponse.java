/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.Set;
import java.util.UUID;

import com.healthram.domain.patient.enums.LinkScope;

/**
 * A patient a consumer account may act for.
 *
 * @param patientId the patient id
 * @param uhid the HealthRam patient number, for example {@code HR-24871}
 * @param fullName the patient's name
 * @param relationship how the account holder is related, for example {@code self} or {@code son}
 * @param self {@code true} for the account holder's own patient record
 * @param scope what the account may do for the patient
 */
public record LinkedPatientResponse(
    UUID patientId,
    String uhid,
    String fullName,
    String relationship,
    boolean self,
    Set<LinkScope> scope) {

  /** Makes the scope immutable. */
  public LinkedPatientResponse {
    scope = Set.copyOf(scope);
  }
}
