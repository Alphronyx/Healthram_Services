/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.auth.entity.LoginEvent;

/** Appends to and counts {@code identity.login_event}. */
public interface LoginEventRepository extends JpaRepository<LoginEvent, Long> {

  /**
   * Counts events of one kind for an account since a time; used for the staff password lockout.
   *
   * @param userId the account
   * @param event the event name, for example {@code password_failed}
   * @param since the start of the window (exclusive)
   * @return the count
   */
  long countByUserIdAndEventAndOccurredAtAfter(UUID userId, String event, Instant since);
}
