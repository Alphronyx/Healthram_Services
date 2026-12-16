/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Withdrawing a caregiver's access (screen 5.5).
 *
 * @param reason why, in a few words; optional
 */
public record WithdrawAccessRequest(
    @Schema(example = "No longer needed") @Size(max = 200) String reason) {

  /** Returns a description without the reason text. */
  @Override
  public String toString() {
    return "WithdrawAccessRequest[]";
  }
}
