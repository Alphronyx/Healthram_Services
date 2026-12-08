/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import com.healthram.domain.patient.entity.Patient;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link Patient}. */
@Repository
public interface PatientRepository extends JpaRepository<Patient, UUID> {

  Optional<Patient> findByMobileNumber(String mobileNumber);

  boolean existsByMobileNumber(String mobileNumber);
}
