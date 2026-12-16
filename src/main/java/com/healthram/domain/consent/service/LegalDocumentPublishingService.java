/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.consent.dto.request.PublishLegalDocumentRequest;
import com.healthram.domain.consent.dto.response.LegalDocumentResponse;
import com.healthram.domain.consent.dto.response.LegalDocumentSummary;
import com.healthram.domain.consent.enums.LegalDocumentType;

/**
 * Publishing new versions of the legal texts from the admin console (screen 9.6), so that the Terms
 * of Use and Privacy Policy change without an app release (screens 1.5, 1.6).
 */
public interface LegalDocumentPublishingService {

  /**
   * Publishes a new version in English, or a translation of the current English version. The text
   * is in force at once: patients see it the next time they open it.
   *
   * @param request the text
   * @param staffId the staff member publishing it
   * @return the published version
   * @throws com.healthram.common.exception.HealthRamException with {@code VALIDATION_FAILED},
   *     {@code LEGAL_DOCUMENT_VERSION_EXISTS}, {@code LEGAL_DOCUMENT_VERSION_NOT_NEWER} or {@code
   *     LEGAL_DOCUMENT_NOT_CURRENT_VERSION}
   */
  LegalDocumentResponse publish(PublishLegalDocumentRequest request, UUID staffId);

  /**
   * Lists every published version and language of a document, newest first.
   *
   * @param type the document
   * @return the versions
   */
  List<LegalDocumentSummary> versions(LegalDocumentType type);
}
