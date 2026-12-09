/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.healthram.domain.prescription.entity.Prescription;
import com.healthram.domain.prescription.enums.PrescriptionStatus;

@Repository
public interface PrescriptionRepository extends JpaRepository<Prescription, UUID> {

  List<Prescription> findByPatientIdOrderByCreatedAtDesc(UUID patientId);

  List<Prescription> findByPatientIdAndStatus(UUID patientId, PrescriptionStatus status);
}
