/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.Address;

/** Reads and writes {@code patient.address}. */
public interface AddressRepository extends JpaRepository<Address, UUID> {

  /**
   * Returns a patient's default delivery address.
   *
   * @param patientId the patient
   * @return the default address, if one is saved
   */
  Optional<Address> findFirstByPatientIdAndIsDefaultTrueAndDeletedAtIsNull(UUID patientId);

  /**
   * Lists a patient's saved addresses, the default first, then oldest first.
   *
   * @param patientId the patient
   * @return the live addresses
   */
  List<Address> findByPatientIdAndDeletedAtIsNullOrderByIsDefaultDescCreatedAtAsc(UUID patientId);

  /**
   * Counts a patient's saved addresses.
   *
   * @param patientId the patient
   * @return how many are live
   */
  long countByPatientIdAndDeletedAtIsNull(UUID patientId);

  /**
   * Reads one of a patient's live addresses.
   *
   * @param id the address
   * @param patientId the patient it must belong to
   * @return the address, if live and the patient's
   */
  Optional<Address> findByIdAndPatientIdAndDeletedAtIsNull(UUID id, UUID patientId);
}
