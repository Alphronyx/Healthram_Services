/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import com.healthram.domain.patient.enums.EnrollmentStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.status_history}: append-only history of enrolment status, written only by a
 * database trigger. Read-only to the application.
 */
@Entity
@Immutable
@Table(schema = "patient", name = "status_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PatientStatusHistory {

  @Id private Long id;

  private UUID patientId;

  private EnrollmentStatus fromStatus;

  private EnrollmentStatus toStatus;

  /** From the transaction setting {@code app.reason}. */
  private String reason;

  /** From the transaction setting {@code app.actor_id}. */
  private UUID actorId;

  private Instant changedAt;
}
