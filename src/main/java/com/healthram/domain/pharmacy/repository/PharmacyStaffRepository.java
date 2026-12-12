/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.pharmacy.entity.PharmacyStaff;

/** Reads and writes {@code pharmacy.staff}. */
public interface PharmacyStaffRepository extends JpaRepository<PharmacyStaff, PharmacyStaff.Key> {

  /**
   * Lists everyone who works or worked at a pharmacy, newest first.
   *
   * @param pharmacyId the pharmacy
   * @return the staff records
   */
  List<PharmacyStaff> findByPharmacyIdOrderByJoinedAtDesc(UUID pharmacyId);

  /**
   * Returns one person's record at a pharmacy.
   *
   * @param pharmacyId the pharmacy
   * @param userId the person
   * @return the record, if any
   */
  Optional<PharmacyStaff> findByPharmacyIdAndUserId(UUID pharmacyId, UUID userId);
}
