/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.SelfReportedMedicine;

/** Reads and writes {@code patient.self_reported_medicine}. */
public interface SelfReportedMedicineRepository extends JpaRepository<SelfReportedMedicine, UUID> {

  /**
   * Lists a patient's medicines that have not been removed, oldest first.
   *
   * @param patientId the patient
   * @return the medicines, refuted and replaced ones included
   */
  List<SelfReportedMedicine> findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(
      UUID patientId);
}
