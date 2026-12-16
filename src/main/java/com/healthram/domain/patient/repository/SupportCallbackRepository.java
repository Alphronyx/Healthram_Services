/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.patient.entity.SupportCallback;

/** Support call-backs. */
public interface SupportCallbackRepository extends JpaRepository<SupportCallback, UUID> {

  /**
   * Lists call-backs in a status, in the order the page request gives.
   *
   * @param status {@code open} or {@code closed}
   * @param pageable the page and order
   * @return the page
   */
  Page<SupportCallback> findByStatus(String status, Pageable pageable);

  /**
   * Locks a call-back, so that two agents recording a call at once do not lose one.
   *
   * @param id the call-back
   * @return the call-back
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from SupportCallback c where c.id = :id")
  Optional<SupportCallback> findForUpdate(@Param("id") UUID id);
}
