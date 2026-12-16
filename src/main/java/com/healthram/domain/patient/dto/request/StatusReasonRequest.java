/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Why a staff member suspends a patient or lifts the suspension (screen 5.11). Kept in the status
 * history.
 *
 * @param reason the reason, for example "Payment dispute"
 */
public record StatusReasonRequest(
    @Schema(example = "Payment dispute under review") @NotBlank @Size(max = 200) String reason) {

  /** Returns a description without the reason text. */
  @Override
  public String toString() {
    return "StatusReasonRequest[]";
  }
}
