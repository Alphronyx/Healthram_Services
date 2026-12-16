/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.time.LocalDate;
import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.dto.request.HealthProfileRequest;
import com.healthram.domain.patient.dto.response.HealthProfileResponse;
import com.healthram.domain.patient.enums.Gender;

/**
 * A patient's allergies, conditions and pregnancy answer (screen 1.10).
 *
 * <p>Who may do what: reading needs the patient's own login or VIEW; saving needs the patient's own
 * login, MANAGE_CONSENT or ORDER, because the family member who uploads a prescription is the one
 * asked. Every saved answer records the login that gave it.
 */
public interface HealthProfileService {

  /**
   * Returns the patient's current answers.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the answers
   */
  HealthProfileResponse healthProfile(UUID accountId, UUID patientId);

  /**
   * Saves the screen in one transaction. Earlier entries nobody has checked are replaced; entries a
   * pharmacist has checked are kept.
   *
   * @param accountId the signed-in consumer, recorded as who answered
   * @param patientId the patient
   * @param answers the answers
   * @return the answers as now saved
   */
  HealthProfileResponse save(UUID accountId, UUID patientId, HealthProfileRequest answers);

  /**
   * Checks 1.10 answers sent with Create account, before the profile exists: the pregnancy answer
   * is allowed only for women aged 18 and over, and every allergen id must exist. Saves nothing.
   *
   * @param answers the answers
   * @param gender the new patient's gender
   * @param dateOfBirth the new patient's date of birth
   * @throws HealthRamException with {@code VALIDATION_FAILED} if they cannot be saved
   */
  void checkNewPatient(HealthProfileRequest answers, Gender gender, LocalDate dateOfBirth);
}
