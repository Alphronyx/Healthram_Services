/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.patient.enums.CallOutcome;
import com.healthram.domain.patient.enums.CallbackOutcome;
import com.healthram.domain.patient.enums.CallbackStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.support_callback}: a patient support must call. Today, a sign-up in an area not
 * served yet (screen 1.9).
 */
@Entity
@Table(schema = "patient", name = "support_callback")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupportCallback {

  /** The only reason so far. */
  public static final String UNSERVED_PINCODE = "unserved_pincode";

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private String reason;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false, updatable = false)
  private UUID accountId;

  @Column(name = "call_mobile_e164", nullable = false, updatable = false)
  private String callMobileE164;

  @Column(nullable = false, updatable = false)
  private String languageCode;

  @Column(nullable = false, updatable = false)
  private String pincode;

  @Column(nullable = false, updatable = false)
  private String city;

  @Column(nullable = false, updatable = false)
  private boolean smsRequested;

  @Column(nullable = false)
  private String status;

  private String outcome;

  @Column(nullable = false)
  private int attemptCount;

  private Instant lastAttemptAt;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  private Instant closedAt;

  private UUID closedBy;

  /**
   * Opens a call-back for a sign-up in an area not served yet.
   *
   * @param patientId the new patient
   * @param accountId the account that signed up
   * @param callMobileE164 the number to call: the account's mobile
   * @param languageCode the account's language
   * @param pincode the PIN code not served
   * @param city the city typed
   * @param smsRequested whether the patient also asked for an SMS when delivery starts
   * @param now the sign-up time
   * @return the call-back
   */
  public static SupportCallback unservedArea(
      UUID patientId,
      UUID accountId,
      String callMobileE164,
      String languageCode,
      String pincode,
      String city,
      boolean smsRequested,
      Instant now) {
    var callback = new SupportCallback();
    callback.reason = UNSERVED_PINCODE;
    callback.patientId = patientId;
    callback.accountId = accountId;
    callback.callMobileE164 = callMobileE164;
    callback.languageCode = languageCode;
    callback.pincode = pincode;
    callback.city = city;
    callback.smsRequested = smsRequested;
    callback.status = CallbackStatus.OPEN.dbValue();
    callback.createdAt = now;
    return callback;
  }

  /**
   * Records a call. A call that is answered, refused or reaches a wrong number closes the
   * call-back; an unanswered one keeps it open until {@code maxCalls} calls, then closes it as
   * unreachable.
   *
   * @param call what happened
   * @param maxCalls the calls allowed before giving up
   * @param staffId who called
   * @param now when
   */
  public void recordCall(CallOutcome call, int maxCalls, UUID staffId, Instant now) {
    attemptCount++;
    lastAttemptAt = now;
    if (call.closes() || attemptCount >= maxCalls) {
      status = CallbackStatus.CLOSED.dbValue();
      outcome = CallbackOutcome.of(call).dbValue();
      closedAt = now;
      closedBy = staffId;
    }
  }

  /**
   * Reports whether support still has to call.
   *
   * @return {@code true} if open
   */
  public boolean isOpen() {
    return CallbackStatus.OPEN.dbValue().equals(status);
  }

  /**
   * Returns the status.
   *
   * @return open or closed
   */
  public CallbackStatus statusValue() {
    return CallbackStatus.valueOf(status.toUpperCase(Locale.ROOT));
  }

  /**
   * Returns how it ended.
   *
   * @return the outcome, or {@code null} while open
   */
  public CallbackOutcome outcomeValue() {
    return outcome == null ? null : CallbackOutcome.valueOf(outcome.toUpperCase(Locale.ROOT));
  }
}
