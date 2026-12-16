/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.patient.enums.DataRequestKind;
import com.healthram.domain.patient.enums.DataRequestStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.data_request}: a download, correction or deletion request from screen 5.5. At most
 * one open request of each kind per patient. Completed by the compliance team.
 */
@Entity
@Table(schema = "patient", name = "data_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DataRequest {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false, updatable = false)
  private DataRequestKind kind;

  @Column(nullable = false)
  private DataRequestStatus status;

  /** What to correct, or a note; required for a correction. */
  @Column(updatable = false)
  private String details;

  @Column(nullable = false, updatable = false)
  private UUID requestedBy;

  /** The OTP that confirmed a download or deletion. */
  @Column(updatable = false)
  private UUID otpChallengeId;

  @Column(nullable = false, updatable = false)
  private Instant requestedAt;

  @Column(nullable = false, updatable = false)
  private Instant dueAt;

  private Instant closedAt;

  /** The staff member, or the patient's side for a cancellation. */
  private UUID closedBy;

  private String resolution;

  /**
   * Opens a request.
   *
   * @param patientId the patient
   * @param kind what is asked for
   * @param details the patient's words; required for a correction
   * @param requestedBy the signed-in login
   * @param otpChallengeId the OTP that confirmed it; required unless a correction
   * @param now the time of the request
   * @param dueAt when it must be done
   * @return the new, unsaved request
   */
  public static DataRequest open(
      UUID patientId,
      DataRequestKind kind,
      String details,
      UUID requestedBy,
      UUID otpChallengeId,
      Instant now,
      Instant dueAt) {
    var request = new DataRequest();
    request.patientId = patientId;
    request.kind = kind;
    request.status = DataRequestStatus.OPEN;
    request.details = details;
    request.requestedBy = requestedBy;
    request.otpChallengeId = otpChallengeId;
    request.requestedAt = now;
    request.dueAt = dueAt;
    return request;
  }

  /**
   * Reports whether the request is still waiting.
   *
   * @return {@code true} if open
   */
  public boolean isOpen() {
    return status == DataRequestStatus.OPEN;
  }

  /**
   * Closes the request.
   *
   * @param outcome completed, rejected or cancelled
   * @param by who closed it
   * @param resolution what was done, or why not; optional
   * @param now the time
   * @throws IllegalStateException if the request is already closed
   * @throws IllegalArgumentException if the outcome is {@code OPEN}
   */
  public void close(DataRequestStatus outcome, UUID by, String resolution, Instant now) {
    if (!isOpen()) {
      throw new IllegalStateException("already closed: " + status);
    }
    if (outcome == DataRequestStatus.OPEN) {
      throw new IllegalArgumentException("not an outcome");
    }
    this.status = outcome;
    this.closedBy = by;
    this.resolution = resolution;
    this.closedAt = now;
  }
}
