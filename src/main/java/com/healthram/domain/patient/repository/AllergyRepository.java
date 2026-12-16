/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.Allergy;

/** Reads and writes {@code patient.allergy}. */
public interface AllergyRepository extends JpaRepository<Allergy, UUID> {

  /**
   * Lists a patient's allergies that have not been removed, oldest first.
   *
   * @param patientId the patient
   * @return the allergies, refuted ones included
   */
  List<Allergy> findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(UUID patientId);
}
