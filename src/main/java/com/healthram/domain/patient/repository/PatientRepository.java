/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.healthram.domain.patient.entity.Patient;

/** Spring Data JPA repository for {@link Patient}. */
@Repository
public interface PatientRepository extends JpaRepository<Patient, UUID> {

  Optional<Patient> findByMobileNumber(String mobileNumber);

  boolean existsByMobileNumber(String mobileNumber);
}
