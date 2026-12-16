/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code consent.consent_type_text}: the wording of one consent purpose as shown to the patient, in
 * one language and version. Published rows cannot change; a ledger row records the one that was on
 * screen.
 */
@Entity
@Immutable
@Table(schema = "consent", name = "consent_type_text")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConsentTypeText {

  @Id private UUID id;

  @Column(nullable = false)
  private String consentType;

  @Column(nullable = false)
  private String version;

  @Column(nullable = false)
  private String languageCode;

  @Column(nullable = false)
  private String title;

  /** The small line under the purpose, for example "Required to deliver your order". */
  private String explanation;

  @Column(nullable = false)
  private Instant publishedAt;

  /** SHA-256 of the title and explanation, set by the database. */
  @Column(nullable = false)
  private String contentHash;
}
