/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.service.impl;

import java.time.Clock;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.consent.dto.request.PublishLegalDocumentRequest;
import com.healthram.domain.consent.dto.response.LegalDocumentResponse;
import com.healthram.domain.consent.dto.response.LegalDocumentSummary;
import com.healthram.domain.consent.dto.response.LegalSection;
import com.healthram.domain.consent.entity.LegalDocument;
import com.healthram.domain.consent.enums.LegalDocumentType;
import com.healthram.domain.consent.repository.LegalDocumentRepository;
import com.healthram.domain.consent.service.ConsentService;
import com.healthram.domain.consent.service.LegalDocumentPublishingService;
import com.healthram.domain.reference.service.LanguageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Publishes legal texts. The rules keep what patients see and what they agreed to unambiguous:
 *
 * <ul>
 *   <li>English is the authoritative text. A new version is published in English first and must be
 *       later than the current one; translations follow, for the current version only.
 *   <li>A published version never changes (the database refuses it); a correction is a new version.
 *   <li>Two staff members cannot publish competing versions at once: publishing a type is locked
 *       while a new version is checked and inserted.
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LegalDocumentPublishingServiceImpl implements LegalDocumentPublishingService {

  private static final String ENGLISH = "en";

  /** Section ids are used as anchors by the apps and in the PDF. */
  private static final Pattern SECTION_ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

  /** The stored text, as JSON; far above any real legal text, far below a problem. */
  private static final int MAX_TEXT_CHARS = 100_000;

  private final LegalDocumentRepository documents;
  private final ConsentService consents;
  private final LanguageService languages;
  private final ObjectMapper objectMapper;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public LegalDocumentResponse publish(PublishLegalDocumentRequest request, UUID staffId) {
    var type =
        LegalDocumentType.fromDbValue(request.type())
            .orElseThrow(() -> new HealthRamException(ErrorCode.VALIDATION_FAILED, request.type()));
    requireOfferedLanguage(request.languageCode());
    var sections = sectionsJson(request.sections());

    UUID id;
    try {
      id =
          transactions.execute(
              tx -> {
                checkVersion(type, request);
                return documents
                    .saveAndFlush(
                        LegalDocument.publish(
                            type.dbValue(),
                            request.version(),
                            request.languageCode(),
                            request.title().strip(),
                            blankToNull(request.subtitle()),
                            sections,
                            clock.instant(),
                            staffId))
                    .getId();
              });
    } catch (DataIntegrityViolationException e) {
      // The same version and language published by someone else a moment earlier.
      throw new HealthRamException(
          ErrorCode.LEGAL_DOCUMENT_VERSION_EXISTS,
          "legal_document_version_exists",
          request.version());
    }
    log.info(
        "Legal document published: type={} version={} language={} id={} by={}",
        type.dbValue(),
        request.version(),
        request.languageCode(),
        id,
        staffId);
    // Read back after commit: the database computed the content hash.
    return consents.document(id);
  }

  /** {@inheritDoc} */
  @Override
  public List<LegalDocumentSummary> versions(LegalDocumentType type) {
    return documents.findByDocTypeOrderByPublishedAtDescLanguageCodeAsc(type.dbValue()).stream()
        .map(
            d ->
                new LegalDocumentSummary(
                    d.getId(),
                    d.getDocType(),
                    d.getVersion(),
                    d.getLanguageCode(),
                    d.getTitle(),
                    d.getPublishedAt()))
        .toList();
  }

  /** Runs in the publishing transaction; publishing this type is locked until it ends. */
  private void checkVersion(LegalDocumentType type, PublishLegalDocumentRequest request) {
    var docType = type.dbValue();
    documents.lockPublishing(docType);
    var current =
        documents.findFirstByDocTypeAndLanguageCodeOrderByPublishedAtDescVersionDesc(
            docType, ENGLISH);
    if (documents
        .findByDocTypeAndVersionAndLanguageCode(docType, request.version(), request.languageCode())
        .isPresent()) {
      throw new HealthRamException(
          ErrorCode.LEGAL_DOCUMENT_VERSION_EXISTS,
          "legal_document_version_exists",
          request.version());
    }
    if (ENGLISH.equals(request.languageCode())) {
      if (current.isPresent()
          && VERSION_ORDER.compare(request.version(), current.get().getVersion()) <= 0) {
        throw new HealthRamException(
            ErrorCode.LEGAL_DOCUMENT_VERSION_NOT_NEWER,
            "legal_document_version_not_newer",
            current.get().getVersion());
      }
      return;
    }
    var currentVersion = current.map(LegalDocument::getVersion).orElse("-");
    if (!currentVersion.equals(request.version())) {
      throw new HealthRamException(
          ErrorCode.LEGAL_DOCUMENT_NOT_CURRENT_VERSION,
          "legal_document_not_current_version",
          currentVersion);
    }
  }

  /** {@code major.minor}, compared as numbers: 1.10 is later than 1.9. */
  static final Comparator<String> VERSION_ORDER =
      Comparator.<String>comparingInt(v -> Integer.parseInt(v.substring(0, v.indexOf('.'))))
          .thenComparingInt(v -> Integer.parseInt(v.substring(v.indexOf('.') + 1)));

  private void requireOfferedLanguage(String languageCode) {
    var offered = languages.activeLanguages().stream().anyMatch(l -> l.code().equals(languageCode));
    if (!offered) {
      throw new HealthRamException(
          ErrorCode.VALIDATION_FAILED, "language " + languageCode + " is not offered");
    }
  }

  private String sectionsJson(List<LegalSection> sections) {
    var ids = new HashSet<String>();
    for (var section : sections) {
      if (section.id() == null || !SECTION_ID.matcher(section.id()).matches()) {
        throw new HealthRamException(
            ErrorCode.VALIDATION_FAILED, "section id must be lower-case words joined by hyphens");
      }
      if (!ids.add(section.id())) {
        throw new HealthRamException(
            ErrorCode.VALIDATION_FAILED, "section id " + section.id() + " is used twice");
      }
    }
    String json;
    try {
      json = objectMapper.writeValueAsString(sections);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("legal sections could not be written as JSON", e);
    }
    if (json.length() > MAX_TEXT_CHARS) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "the text is too long");
    }
    return json;
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
