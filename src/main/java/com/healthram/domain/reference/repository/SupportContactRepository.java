/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.reference.entity.SupportContact;

/** Reads and writes {@code ref.support_contact}. */
public interface SupportContactRepository extends JpaRepository<SupportContact, String> {

  /**
   * Reads a line if the apps should show it.
   *
   * @param purpose which line
   * @return the line, if it is set up and active
   */
  Optional<SupportContact> findByPurposeAndIsActiveTrue(String purpose);
}
