/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.entity.SupportCallback;
import com.healthram.domain.patient.enums.CallbackOutcome;
import com.healthram.domain.patient.enums.CallbackStatus;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A patient support has to call, on the support worklist.
 *
 * @param id the call-back
 * @param reason why: {@code unserved_pincode}
 * @param status open or closed
 * @param outcome how it ended; {@code null} while open
 * @param patientId the patient
 * @param uhid the patient's UHID
 * @param patientName the patient's name
 * @param callMobile the number to call, in E.164
 * @param languageCode the language to speak
 * @param pincode the PIN code not served
 * @param city the city typed
 * @param smsRequested whether they also asked for an SMS when delivery starts
 * @param attemptCount the calls made
 * @param lastAttemptAt the last call
 * @param createdAt when the patient signed up
 * @param closedAt when it was closed
 */
@Schema(description = "A patient support has to call")
public record SupportCallbackResponse(
    UUID id,
    String reason,
    CallbackStatus status,
    CallbackOutcome outcome,
    UUID patientId,
    String uhid,
    String patientName,
    String callMobile,
    String languageCode,
    String pincode,
    String city,
    boolean smsRequested,
    int attemptCount,
    Instant lastAttemptAt,
    Instant createdAt,
    Instant closedAt) {

  /**
   * Builds the response.
   *
   * @param callback the call-back
   * @param patient the patient, or {@code null} if it is no longer readable
   * @return the response
   */
  public static SupportCallbackResponse of(SupportCallback callback, Patient patient) {
    return new SupportCallbackResponse(
        callback.getId(),
        callback.getReason(),
        callback.statusValue(),
        callback.outcomeValue(),
        callback.getPatientId(),
        patient == null ? null : patient.getUhid(),
        patient == null ? null : patient.getFullName(),
        callback.getCallMobileE164(),
        callback.getLanguageCode(),
        callback.getPincode(),
        callback.getCity(),
        callback.isSmsRequested(),
        callback.getAttemptCount(),
        callback.getLastAttemptAt(),
        callback.getCreatedAt(),
        callback.getClosedAt());
  }

  /** Keeps personal details out of logs. */
  @Override
  public String toString() {
    return "SupportCallbackResponse[id=" + id + ", status=" + status + ", outcome=" + outcome + "]";
  }
}
