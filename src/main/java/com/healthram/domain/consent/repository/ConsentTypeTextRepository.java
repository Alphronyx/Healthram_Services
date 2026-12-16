/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.healthram.domain.consent.entity.ConsentTypeText;

/** Reads {@code consent.consent_type_text}. */
public interface ConsentTypeTextRepository extends JpaRepository<ConsentTypeText, UUID> {

  /**
   * Finds the current wording of each purpose. The current version is the latest one in the
   * authoritative language (English), which is published first; it is returned in the language
   * wanted when that translation of the same version exists, otherwise in English. An older
   * translation is never returned: it is no longer in force, as with the legal documents.
   *
   * @param types the {@code consent_type} codes
   * @param languageCode the language wanted
   * @param authoritativeLanguage the language every version is published in first
   * @return at most one text per purpose
   */
  @Query(
      nativeQuery = true,
      value =
          """
          WITH current_version AS (
              SELECT DISTINCT ON (consent_type) consent_type, version
                FROM consent.consent_type_text
               WHERE consent_type IN (:types)
                 AND language_code = :authoritativeLanguage
               ORDER BY consent_type, published_at DESC, version DESC)
          SELECT DISTINCT ON (t.consent_type) t.*
            FROM consent.consent_type_text t
            JOIN current_version c
              ON c.consent_type = t.consent_type AND c.version = t.version
           WHERE t.language_code IN (:languageCode, :authoritativeLanguage)
           ORDER BY t.consent_type, (t.language_code = :languageCode) DESC
          """)
  List<ConsentTypeText> findLatest(
      Collection<String> types, String languageCode, String authoritativeLanguage);
}
