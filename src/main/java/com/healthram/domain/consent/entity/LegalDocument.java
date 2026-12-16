/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code consent.legal_document}: a published version of terms, privacy notice, family-access or
 * guardian-consent text in one language, with the text as structured JSON. Read-only here; the
 * database refuses any change to a published version (a change is a new version).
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
  private String title;

  private String subtitle;

  /** The text as JSON: a list of sections, see {@code LegalSection}. */
  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false)
  private String sections;

  /** SHA-256 of the text, set by the database. */
  @Column(nullable = false)
  private String contentHash;

  @Column(nullable = false)
  private Instant publishedAt;

  private UUID publishedBy;

  /**
   * A new version of a legal text, to be inserted. The database computes {@code contentHash} and
   * refuses any later change to the text.
   *
   * @param docType the document type
   * @param version the version, for example {@code 1.1}
   * @param languageCode the language
   * @param title the title
   * @param subtitle the line under the title, or {@code null}
   * @param sections the text as JSON
   * @param publishedAt when it is published
   * @param publishedBy the staff member publishing it
   * @return the document
   */
  public static LegalDocument publish(
      String docType,
      String version,
      String languageCode,
      String title,
      String subtitle,
      String sections,
      Instant publishedAt,
      UUID publishedBy) {
    var document = new LegalDocument();
    document.id = UUID.randomUUID();
    document.docType = docType;
    document.version = version;
    document.languageCode = languageCode;
    document.title = title;
    document.subtitle = subtitle;
    document.sections = sections;
    // Replaced by the database trigger with SHA-256 of the text.
    document.contentHash = "pending";
    document.publishedAt = publishedAt;
    document.publishedBy = publishedBy;
    return document;
  }
}
