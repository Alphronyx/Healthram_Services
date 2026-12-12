/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.entity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code consent.abdm_consent_artefact}: a consent artefact issued by ABDM's consent manager,
 * letting a health information user see records HealthRam holds. ABDM owns its lifecycle; this is
 * HealthRam's copy.
 */
@Entity
@Table(schema = "consent", name = "abdm_consent_artefact")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AbdmConsentArtefact {

  @Id @UuidGenerator private UUID id;

  /** ABDM's id. */
  @Column(nullable = false, updatable = false)
  private String artefactId;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false)
  private String abhaAddress;

  /** The health information user, for example a hospital. */
  @Column(nullable = false)
  private String requesterName;

  /** ABDM purpose code, for example {@code CAREMGT}. */
  @Column(nullable = false)
  private String purposeCode;

  /** Health information types, for example {@code Prescription}. */
  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(nullable = false)
  private List<String> hiTypes;

  @Column(nullable = false)
  private Instant dataFrom;

  @Column(nullable = false)
  private Instant dataTo;

  @Column(nullable = false)
  private Instant expiresAt;

  /** {@code requested}, {@code granted}, {@code denied}, {@code revoked} or {@code expired}. */
  @Column(nullable = false)
  private String status;

  @Column(nullable = false)
  private Instant receivedAt;

  @Column(nullable = false)
  private Instant statusChangedAt;
}
