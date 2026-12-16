/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.PatientStatusHistory;

/** Reads {@code patient.status_history}, which only the database trigger writes. */
public interface PatientStatusHistoryRepository extends JpaRepository<PatientStatusHistory, Long> {

  /**
   * Returns the patient's latest status change.
   *
   * @param patientId the patient
   * @return the latest change, if any
   */
  Optional<PatientStatusHistory> findFirstByPatientIdOrderByIdDesc(UUID patientId);
}
