/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.consent.entity.ConsentLedgerEntry;

/** Appends to {@code consent.consent_ledger}; the database refuses updates and deletes. */
public interface ConsentLedgerRepository extends JpaRepository<ConsentLedgerEntry, Long> {

  /**
   * Reads a patient's latest decision on one consent type, with its evidence.
   *
   * @param patientId the patient
   * @param consentType the {@code consent_type} code
   * @return the latest row, or empty if never asked
   */
  Optional<ConsentLedgerEntry> findFirstByPatientIdAndConsentTypeOrderByCapturedAtDescIdDesc(
      UUID patientId, String consentType);
}
