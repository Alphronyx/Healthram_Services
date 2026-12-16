/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.dto.command.PatientRegistration;
import com.healthram.domain.patient.dto.response.RegisteredPatientResponse;

/**
 * Creates patient profiles at sign-up (Flow B, screens 1.7–1.12 and 1.16; BR-ENR-002, BR-ENR-004,
 * BR-PAT-001).
 */
public interface PatientRegistrationService {

  /**
   * Checks a registration without writing anything, so that an OTP is not used up on a request that
   * would fail: who must consent for the person's age, a mobile number for an adult family member,
   * no second own profile, and a state for an unknown PIN code. Consents are checked by the consent
   * service.
   *
   * @param registration the registration
   * @throws HealthRamException with {@code GUARDIAN_REQUIRED}, {@code GUARDIAN_NOT_ALLOWED}, {@code
   *     PATIENT_MOBILE_REQUIRED}, {@code PROFILE_ALREADY_EXISTS} or {@code ADDRESS_STATE_REQUIRED}
   */
  void check(PatientRegistration registration);

  /**
   * Checks again, then writes, in the caller's transaction: the patient, the guardian of a minor,
   * the consent ledger rows, the default address and the account link; and moves the patient to
   * {@code pending_pharmacist}. Publishes {@code UnservedAreaSignupEvent} for a PIN code we do not
   * deliver to.
   *
   * @param registration the registration; for a family member, with the verified OTP in its
   *     evidence
   * @return the new profile
   * @throws HealthRamException as {@link #check}, or from the consent service
   */
  RegisteredPatientResponse register(PatientRegistration registration);
}
