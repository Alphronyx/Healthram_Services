/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.care.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.healthram.domain.care.entity.DoseSchedule;

@Repository
public interface DoseScheduleRepository extends JpaRepository<DoseSchedule, UUID> {

  List<DoseSchedule> findByPatientIdAndIsActiveTrue(UUID patientId);
}
