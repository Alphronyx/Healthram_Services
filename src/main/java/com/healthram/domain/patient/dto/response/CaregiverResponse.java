/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.healthram.domain.patient.enums.LinkScope;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Another account that may act for the patient ("Caregiver access", screen 5.5), for example "Ravi
 * (son) can see orders · agreed by you 12 Sep · withdraw".
 *
 * @param accountId the caregiver's account
 * @param name the caregiver's name; omitted if they have not given one
 * @param relationship how they are related to the patient, for example {@code son}
 * @param scope what they may do
 * @param grantedAt when the access was agreed
 * @param you {@code true} if this is the signed-in account
 */
public record CaregiverResponse(
    UUID accountId,
    @Schema(example = "Ravi Iyer") String name,
    @Schema(example = "son") String relationship,
    Set<LinkScope> scope,
    Instant grantedAt,
    boolean you) {

  /** Makes the scope immutable. */
  public CaregiverResponse {
    scope = Set.copyOf(scope);
  }
}
