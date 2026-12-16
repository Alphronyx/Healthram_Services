/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.patient.enums.CallOutcome;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code patient.support_callback_attempt}: one call made for a call-back. Never changed. */
@Entity
@Immutable
@Table(schema = "patient", name = "support_callback_attempt")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupportCallbackAttempt {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false)
  private UUID callbackId;

  @Column(nullable = false)
  private String outcome;

  private String note;

  @Column(nullable = false)
  private UUID attemptedBy;

  @Column(nullable = false)
  private Instant attemptedAt;

  /**
   * Records a call.
   *
   * @param callbackId the call-back
   * @param outcome what happened
   * @param note what was said, or {@code null}
   * @param attemptedBy who called
   * @param attemptedAt when
   * @return the record
   */
  public static SupportCallbackAttempt of(
      UUID callbackId, CallOutcome outcome, String note, UUID attemptedBy, Instant attemptedAt) {
    var attempt = new SupportCallbackAttempt();
    attempt.callbackId = callbackId;
    attempt.outcome = outcome.dbValue();
    attempt.note = note;
    attempt.attemptedBy = attemptedBy;
    attempt.attemptedAt = attemptedAt;
    return attempt;
  }

  /**
   * Returns what happened.
   *
   * @return the outcome
   */
  public CallOutcome outcomeValue() {
    return CallOutcome.valueOf(outcome.toUpperCase(Locale.ROOT));
  }
}
