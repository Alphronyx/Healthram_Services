/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.pharmacy.entity.Pharmacist;

/** Reads and writes {@code pharmacy.pharmacist}. */
public interface PharmacistRepository extends JpaRepository<Pharmacist, UUID> {

  /**
   * Returns a person's registration.
   *
   * @param userId the staff account
   * @return the registration, if any
   */
  Optional<Pharmacist> findByUserId(UUID userId);

  /**
   * Returns the registrations of several people.
   *
   * @param userIds the staff accounts
   * @return their registrations
   */
  List<Pharmacist> findByUserIdIn(Collection<UUID> userIds);

  /**
   * Reports whether a council registration is already on record.
   *
   * @param council the council
   * @param registrationNo the registration number
   * @return {@code true} if taken
   */
  boolean existsByCouncilAndRegistrationNo(String council, String registrationNo);
}
