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
 * {@code consent.legal_document}: a published version of terms, privacy notice, family-access or
 * guardian-consent text in one language. The text itself is in the file store ({@code body_key}).
 * Published versions never change; a change is a new version.
 */
@Entity
@Immutable
@Table(schema = "consent", name = "legal_document")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LegalDocument {

  @Id private UUID id;

  /** {@code terms}, {@code privacy}, {@code family_access} or {@code guardian_consent}. */
  @Column(nullable = false)
  private String docType;

  @Column(nullable = false)
  private String version;

  @Column(nullable = false)
  private String languageCode;

  @Column(nullable = false)
  private String bodyKey;

  @Column(nullable = false)
  private Instant publishedAt;

  private UUID publishedBy;
}
