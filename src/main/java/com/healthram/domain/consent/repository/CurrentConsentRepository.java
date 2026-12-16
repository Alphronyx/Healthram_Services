/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.consent.entity.CurrentConsent;

/** Reads the view {@code consent.current_consent}: the latest decision per patient and type. */
public interface CurrentConsentRepository extends JpaRepository<CurrentConsent, Long> {

  /**
   * Lists a patient's current decisions, one per consent type.
   *
   * @param patientId the patient
   * @return the decisions
   */
  List<CurrentConsent> findByPatientId(UUID patientId);

  /**
   * Reads a patient's current decision on one consent type.
   *
   * @param patientId the patient
   * @param consentType the {@code consent_type} code
   * @return the decision, or empty if never asked
   */
  Optional<CurrentConsent> findByPatientIdAndConsentType(UUID patientId, String consentType);
}
