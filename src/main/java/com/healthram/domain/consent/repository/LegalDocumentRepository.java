/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.consent.entity.LegalDocument;

/** Reads {@code consent.legal_document}. */
public interface LegalDocumentRepository extends JpaRepository<LegalDocument, UUID> {

  /**
   * Returns the latest published version of a document in one language.
   *
   * @param docType {@code terms}, {@code privacy}, {@code family_access} or {@code
   *     guardian_consent}
   * @param languageCode the language
   * @return the latest version, if any is published in that language
   */
  Optional<LegalDocument> findFirstByDocTypeAndLanguageCodeOrderByPublishedAtDescVersionDesc(
      String docType, String languageCode);

  /**
   * Returns one version of a document in one language.
   *
   * @param docType the document type
   * @param version the version, for example {@code 1.1}
   * @param languageCode the language
   * @return the document, if that version is published in that language
   */
  Optional<LegalDocument> findByDocTypeAndVersionAndLanguageCode(
      String docType, String version, String languageCode);

  /**
   * Takes a lock on publishing one type of document until the transaction ends, so that two staff
   * members cannot publish competing versions at once. A transaction-scoped advisory lock: it also
   * works for the first version of a type, when there is no row to lock.
   *
   * @param docType the document type
   * @return always 1
   */
  @Query(
      value =
          "SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtext('legal_document:' || :docType)))"
              + " l",
      nativeQuery = true)
  int lockPublishing(@Param("docType") String docType);

  /**
   * Lists every published version and language of a document, newest first.
   *
   * @param docType the document type
   * @return the documents
   */
  List<LegalDocument> findByDocTypeOrderByPublishedAtDescLanguageCodeAsc(String docType);
}
