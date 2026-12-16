/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.patient.enums.PregnancyAnswer;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.pregnancy_status}: one answer to "Pregnant or breastfeeding?". A new answer
 * supersedes the current one, so the history is kept; at most one row per patient is current.
 */
@Entity
@Table(schema = "patient", name = "pregnancy_status")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PregnancyStatus {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false, updatable = false)
  private PregnancyAnswer status;

  @Column(nullable = false, updatable = false)
  private Instant declaredAt;

  @Column(updatable = false)
  private UUID declaredBy;

  private Instant supersededAt;

  /**
   * Records a new current answer.
   *
   * @param patientId the patient
   * @param status the answer
   * @param declaredBy the login that answered
   * @param now when
   * @return the new answer
   */
  public static PregnancyStatus declare(
      UUID patientId, PregnancyAnswer status, UUID declaredBy, Instant now) {
    var answer = new PregnancyStatus();
    answer.patientId = patientId;
    answer.status = status;
    answer.declaredBy = declaredBy;
    answer.declaredAt = now;
    return answer;
  }

  /**
   * Marks this answer as replaced by a newer one.
   *
   * @param now when
   */
  public void supersede(Instant now) {
    supersededAt = now;
  }
}
