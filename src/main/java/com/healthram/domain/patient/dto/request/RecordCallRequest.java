/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.healthram.domain.patient.enums.CallOutcome;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One call made by support for a call-back.
 *
 * @param outcome what happened
 * @param note what was said; optional
 */
@Schema(description = "A call made for a support call-back")
public record RecordCallRequest(
    @Schema(description = "What happened. NO_ANSWER keeps the call-back open, up to 3 calls")
        @NotNull
        CallOutcome outcome,
    @Schema(description = "What was said", maxLength = 1000) @Size(max = 1000) String note) {

  /** Keeps the note, which may hold health details, out of logs. */
  @Override
  public String toString() {
    return "RecordCallRequest[outcome="
        + outcome
        + ", note="
        + (note == null ? "none" : "***")
        + "]";
  }
}
