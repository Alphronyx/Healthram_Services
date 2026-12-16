/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.patient.entity.Patient;

/** Reads and writes {@code patient.patient}. */
public interface PatientRepository extends JpaRepository<Patient, UUID> {

  /**
   * Reads a patient and locks the row until the transaction ends, so that two saves of the same
   * patient's answers run one after the other instead of interleaving.
   *
   * @param id the patient
   * @return the patient, if it exists
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from Patient p where p.id = :id")
  Optional<Patient> findForUpdate(UUID id);

  /**
   * Sets the language of an account's own profile (the one linked as "self").
   *
   * @param accountId the account
   * @param languageCode the new language
   * @return 1 if the account has its own profile and its language changed, else 0
   */
  @Modifying(flushAutomatically = true)
  @Query(
      "update Patient p set p.languageCode = :languageCode where p.languageCode <> :languageCode"
          + " and p.id in (select l.patientId from AccountLink l where l.accountId = :accountId"
          + " and l.isSelf = true and l.revokedAt is null)")
  int changeOwnProfileLanguage(
      @Param("accountId") UUID accountId, @Param("languageCode") String languageCode);
}
