/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.SupportCallbackAttempt;

/** The calls made for support call-backs. */
public interface SupportCallbackAttemptRepository
    extends JpaRepository<SupportCallbackAttempt, UUID> {

  /**
   * Lists the calls of a call-back, oldest first.
   *
   * @param callbackId the call-back
   * @return the calls
   */
  List<SupportCallbackAttempt> findByCallbackIdOrderByAttemptedAtAsc(UUID callbackId);
}
