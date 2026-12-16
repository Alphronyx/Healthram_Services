/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.healthram.domain.patient.entity.DataRequest;
import com.healthram.domain.patient.enums.DataRequestKind;
import com.healthram.domain.patient.enums.DataRequestStatus;

/** Reads and writes {@code patient.data_request}. */
public interface DataRequestRepository extends JpaRepository<DataRequest, UUID> {

  /**
   * Lists a patient's requests, newest first.
   *
   * @param patientId the patient
   * @return the requests
   */
  List<DataRequest> findByPatientIdOrderByRequestedAtDesc(UUID patientId);

  /**
   * Reports whether a request of this kind is in a status, for example already open.
   *
   * @param patientId the patient
   * @param kind the kind
   * @param status the status
   * @return {@code true} if one is
   */
  boolean existsByPatientIdAndKindAndStatus(
      UUID patientId, DataRequestKind kind, DataRequestStatus status);

  /**
   * Lists requests in a status, for the compliance team.
   *
   * @param status the status
   * @param pageable the page and order
   * @return the page
   */
  Page<DataRequest> findByStatus(DataRequestStatus status, Pageable pageable);

  /**
   * Reads a request and locks it until the transaction ends.
   *
   * @param id the request
   * @return the request, if it exists
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from DataRequest r where r.id = :id")
  Optional<DataRequest> findForUpdate(UUID id);
}
