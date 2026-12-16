/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code consent.consent_ledger}: one consent decision. Append-only: a trigger refuses UPDATE and
 * DELETE, and a withdrawal is a new row with {@code granted = false}. The latest row per patient
 * and type is the current decision ({@link CurrentConsent}).
 *
 * <p>Exactly one of {@code given_by_account} and {@code given_by_guardian_id} is set.
 */
@Entity
@Immutable
@Table(schema = "consent", name = "consent_ledger")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConsentLedgerEntry {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private UUID patientId;

  @Column(nullable = false)
  private String consentType;

  @Column(nullable = false)
  private boolean granted;

  private UUID termsDocId;

  private UUID privacyDocId;

  /** The wording on screen ({@code consent_type_text}); only for the purposes of 1.12. */
  private UUID consentTextId;

  private UUID givenByAccount;

  private UUID givenByGuardianId;

  /** {@code app_otp}, {@code web_otp}, {@code assisted_call} or {@code paper}. */
  @Column(nullable = false)
  private String captureMethod;

  private String evidenceRef;

  private UUID otpChallengeId;

  /** Client IP address ({@code inet}). */
  private String clientIp;

  @Column(nullable = false)
  private Instant capturedAt;

  /**
   * Creates a ledger row. Exactly one of {@code givenByAccount} and {@code givenByGuardianId} must
   * be set; the database checks it.
   *
   * @param patientId the patient
   * @param consentType the {@code consent.consent_type} code
   * @param granted {@code true} to grant, {@code false} to decline or withdraw
   * @param termsDocId the Terms of Use version in force, or {@code null}
   * @param privacyDocId the Privacy Policy version in force, or {@code null}
   * @param consentTextId the wording of the purpose on screen, or {@code null}
   * @param givenByAccount the account that gave it, or {@code null}
   * @param givenByGuardianId the guardian who gave it, or {@code null}
   * @param captureMethod {@code app_otp}, {@code web_otp}, {@code assisted_call} or {@code paper}
   * @param evidenceRef a reference to the session, call or form
   * @param otpChallengeId the OTP that proved the consenting person's phone, or {@code null}
   * @param clientIp the client IP address
   * @param capturedAt when it was given
   */
  @Builder
  private ConsentLedgerEntry(
      UUID patientId,
      String consentType,
      boolean granted,
      UUID termsDocId,
      UUID privacyDocId,
      UUID consentTextId,
      UUID givenByAccount,
      UUID givenByGuardianId,
      String captureMethod,
      String evidenceRef,
      UUID otpChallengeId,
      String clientIp,
      Instant capturedAt) {
    this.patientId = patientId;
    this.consentType = consentType;
    this.granted = granted;
    this.termsDocId = termsDocId;
    this.privacyDocId = privacyDocId;
    this.consentTextId = consentTextId;
    this.givenByAccount = givenByAccount;
    this.givenByGuardianId = givenByGuardianId;
    this.captureMethod = captureMethod;
    this.evidenceRef = evidenceRef;
    this.otpChallengeId = otpChallengeId;
    this.clientIp = clientIp;
    this.capturedAt = capturedAt;
  }
}
