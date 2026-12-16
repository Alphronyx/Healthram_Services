/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import com.healthram.domain.patient.enums.AccountState;
import com.healthram.domain.patient.enums.EnrollmentStatus;
import com.healthram.domain.patient.enums.Gender;
import com.healthram.domain.patient.enums.LinkScope;
import com.healthram.domain.patient.enums.TextSize;

/**
 * A patient's profile as Account shows it (screens 5.1 and 6.21).
 *
 * @param patientId the patient id
 * @param uhid the HealthRam patient number
 * @param fullName the full name
 * @param dateOfBirth the date of birth
 * @param gender the gender
 * @param email the e-mail address for invoices, or {@code null}
 * @param mobile the patient's mobile number, masked, or {@code null}
 * @param languageCode the preferred language
 * @param textSize the text size in the apps and on labels (5.2)
 * @param highContrast stronger colours and borders (5.2)
 * @param screenReaderLabels extra labels for screen readers (5.2)
 * @param enrollmentStatus where the patient is in enrollment
 * @param accountState the status shown to the patient
 * @param relationship how the caller is related to the patient
 * @param self {@code true} for the caller's own profile
 * @param scope what the caller may do for the patient
 * @param defaultAddress the default delivery address, or {@code null}
 */
public record PatientProfileResponse(
    UUID patientId,
    String uhid,
    String fullName,
    LocalDate dateOfBirth,
    Gender gender,
    String email,
    String mobile,
    String languageCode,
    TextSize textSize,
    boolean highContrast,
    boolean screenReaderLabels,
    EnrollmentStatus enrollmentStatus,
    AccountState accountState,
    String relationship,
    boolean self,
    Set<LinkScope> scope,
    AddressResponse defaultAddress) {

  /** Makes the scope immutable. */
  public PatientProfileResponse {
    scope = Set.copyOf(scope);
  }
}
