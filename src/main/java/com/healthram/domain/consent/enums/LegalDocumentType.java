/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.enums;

import java.util.Arrays;
import java.util.Optional;

import com.healthram.common.persistence.DbValued;

/** The kinds of legal text. Mirrors the check on {@code consent.legal_document.doc_type}. */
public enum LegalDocumentType implements DbValued {
  /** Terms of Use (1.5). */
  TERMS,
  /** Privacy Policy (1.6). */
  PRIVACY,
  /** What a family member agrees to when someone else manages their medicines (1.16). */
  FAMILY_ACCESS,
  /** What a guardian agrees to for a patient under 18 (1.16). */
  GUARDIAN_CONSENT;

  /** The path values, as a regular expression for request validation. */
  public static final String PATH_PATTERN = "terms|privacy|family_access|guardian_consent";

  /**
   * Finds the type for a database or path value.
   *
   * @param value for example {@code terms}
   * @return the type, or empty if there is none
   */
  public static Optional<LegalDocumentType> fromDbValue(String value) {
    return Arrays.stream(values()).filter(type -> type.dbValue().equals(value)).findFirst();
  }
}
