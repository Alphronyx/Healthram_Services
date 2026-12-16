/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tells the database who changes a patient's status and why, for the trigger that writes {@code
 * patient.status_history}. The settings last until the transaction ends.
 */
@Component
class StatusChangeContext {

  @PersistenceContext private EntityManager entityManager;

  /**
   * Sets the actor and reason for status changes in the current transaction.
   *
   * @param actorId the login making the change
   * @param reason why, in a few words
   */
  @Transactional(propagation = Propagation.MANDATORY)
  void set(UUID actorId, String reason) {
    entityManager
        .createNativeQuery(
            "select set_config('app.actor_id', :actor, true), set_config('app.reason', :reason,"
                + " true)")
        .setParameter("actor", actorId.toString())
        .setParameter("reason", reason)
        .getSingleResult();
  }
}
