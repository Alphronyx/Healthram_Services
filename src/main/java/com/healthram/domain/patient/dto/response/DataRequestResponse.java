/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.healthram.domain.patient.entity.DataRequest;
import com.healthram.domain.patient.enums.DataRequestKind;
import com.healthram.domain.patient.enums.DataRequestStatus;

/**
 * A data request (screen 5.5).
 *
 * @param requestId the request
 * @param patientId the patient
 * @param kind download, correction or deletion
 * @param status where it stands
 * @param details the patient's words, for a correction; omitted otherwise
 * @param requestedAt when it was asked for
 * @param dueAt when it must be done by
 * @param closedAt when it was closed; omitted while open
 * @param resolution what was done, or why not; omitted until closed
 */
public record DataRequestResponse(
    UUID requestId,
    UUID patientId,
    DataRequestKind kind,
    DataRequestStatus status,
    String details,
    Instant requestedAt,
    Instant dueAt,
    Instant closedAt,
    String resolution) {

  /**
   * Maps a saved request.
   *
   * @param request the request
   * @return the response
   */
  public static DataRequestResponse of(DataRequest request) {
    return new DataRequestResponse(
        request.getId(),
        request.getPatientId(),
        request.getKind(),
        request.getStatus(),
        request.getDetails(),
        request.getRequestedAt(),
        request.getDueAt(),
        request.getClosedAt(),
        request.getResolution());
  }

  /** Returns a description without the patient's words, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "DataRequestResponse[requestId="
        + requestId
        + ", kind="
        + kind
        + ", status="
        + status
        + "]";
  }
}
