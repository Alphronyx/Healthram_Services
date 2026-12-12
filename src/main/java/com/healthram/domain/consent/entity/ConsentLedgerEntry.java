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
}
