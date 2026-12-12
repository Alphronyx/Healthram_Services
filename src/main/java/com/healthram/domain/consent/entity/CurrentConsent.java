/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * View {@code consent.current_consent}: the latest decision per patient and consent type. Keyed by
 * the ledger row it comes from. Read-only.
 */
@Entity
@Immutable
@Table(schema = "consent", name = "current_consent")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CurrentConsent {

  @Id private Long ledgerId;

  private UUID patientId;

  private String consentType;

  private boolean granted;

  private Instant capturedAt;
}
