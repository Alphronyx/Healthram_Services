/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.healthram.domain.patient.entity.SupportCallbackAttempt;
import com.healthram.domain.patient.enums.CallOutcome;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A call-back with the calls made.
 *
 * @param callback the call-back
 * @param calls the calls, oldest first
 */
@Schema(description = "A support call-back with its calls")
public record SupportCallbackDetail(SupportCallbackResponse callback, List<Call> calls) {

  /** Makes the list immutable. */
  public SupportCallbackDetail {
    calls = List.copyOf(calls);
  }

  /**
   * One call.
   *
   * @param outcome what happened
   * @param note what was said
   * @param attemptedBy the staff member
   * @param attemptedAt when
   */
  public record Call(CallOutcome outcome, String note, UUID attemptedBy, Instant attemptedAt) {

    /**
     * Builds the response.
     *
     * @param attempt the call
     * @return the response
     */
    public static Call of(SupportCallbackAttempt attempt) {
      return new Call(
          attempt.outcomeValue(),
          attempt.getNote(),
          attempt.getAttemptedBy(),
          attempt.getAttemptedAt());
    }

    /** Keeps the note out of logs. */
    @Override
    public String toString() {
      return "Call[outcome=" + outcome + ", attemptedAt=" + attemptedAt + "]";
    }
  }
}
