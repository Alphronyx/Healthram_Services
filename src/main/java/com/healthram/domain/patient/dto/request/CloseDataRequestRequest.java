/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.healthram.domain.patient.enums.DataRequestStatus;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The compliance team closes a data request.
 *
 * @param outcome {@code COMPLETED} or {@code REJECTED}
 * @param resolution what was done, or why it was refused; shown to the patient
 */
public record CloseDataRequestRequest(
    @Schema(example = "COMPLETED") @NotNull DataRequestStatus outcome,
    @Schema(example = "Copy sent to the e-mail address on the profile.") @NotBlank @Size(max = 1000)
        String resolution) {

  /** Returns a description without the resolution text. */
  @Override
  public String toString() {
    return "CloseDataRequestRequest[outcome=" + outcome + "]";
  }
}
