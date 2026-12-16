/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The parts of screen 5.5 that are not consents: what we hold and for how long, the patient's data
 * requests and the Grievance Officer. Consents come from {@code /consents}, caregivers from {@code
 * /caregivers}.
 *
 * @param dataHeld "See what we hold": the kinds of record we keep for the patient
 * @param retention how long each kind of record is kept
 * @param requests the patient's data requests, newest first
 * @param grievanceEmail where to write with questions; omitted if not configured
 */
public record PrivacyOverviewResponse(
    @Schema(example = "[\"profile\", \"prescriptions\", \"orders\", \"consents\"]")
        List<String> dataHeld,
    List<RetentionPeriod> retention,
    List<DataRequestResponse> requests,
    @Schema(example = "grievance@healthram.example") String grievanceEmail) {

  /** Makes the lists immutable. */
  public PrivacyOverviewResponse {
    dataHeld = List.copyOf(dataHeld);
    retention = List.copyOf(retention);
    requests = List.copyOf(requests);
  }

  /**
   * How long one kind of record is kept.
   *
   * @param record what is kept, for example {@code prescriptions}
   * @param period how long, for example "3 years after the last order"
   */
  public record RetentionPeriod(String record, String period) {}
}
