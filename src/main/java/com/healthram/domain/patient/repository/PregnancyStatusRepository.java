/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.PregnancyStatus;

/** Reads and writes {@code patient.pregnancy_status}. */
public interface PregnancyStatusRepository extends JpaRepository<PregnancyStatus, UUID> {

  /**
   * Finds the patient's current answer.
   *
   * @param patientId the patient
   * @return the answer not yet superseded, if any
   */
  Optional<PregnancyStatus> findByPatientIdAndSupersededAtIsNull(UUID patientId);
}
