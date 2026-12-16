/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One version of a legal text in one language, with its full text as structured sections. The app
 * draws the sections natively (1.5, 1.6, 1.16), offers {@code pdfUrl} as the download, and sends
 * {@code id} back with the patient's consents, so the ledger records the exact version accepted.
 *
 * @param id the version id
 * @param type {@code terms}, {@code privacy}, {@code family_access} or {@code guardian_consent}
 * @param version the version label
 * @param languageCode the language this text is in
 * @param requestedLanguageCode the language asked for; differs from {@code languageCode} when the
 *     text is not translated yet and English is returned, so the app can say so
 * @param title the title, in the document's language
 * @param subtitle an optional line under the title
 * @param publishedAt when it was published; shown as "last updated"
 * @param sections the text
 * @param contentHash SHA-256 of the text; identifies exactly what was shown, and is the ETag
 * @param pdfUrl the same text as a PDF, generated on request
 */
@Schema(description = "A legal text: Terms of Use, Privacy Policy or a consent text")
public record LegalDocumentResponse(
    @Schema(example = "d0000000-0000-4000-8000-000000000004") UUID id,
    @Schema(example = "privacy") String type,
    @Schema(example = "1.0") String version,
    @Schema(example = "en") String languageCode,
    @Schema(example = "hi") String requestedLanguageCode,
    @Schema(example = "Privacy Policy") String title,
    @Schema(example = "In line with the Digital Personal Data Protection Act, 2023")
        String subtitle,
    Instant publishedAt,
    List<LegalSection> sections,
    @Schema(example = "9f2a6c…") String contentHash,
    @Schema(
            example =
                "https://api.healthram.in/healthram/api/v1/legal-documents/d0000000-0000-4000-8000-000000000004/pdf")
        URI pdfUrl) {

  /** Makes the sections immutable. */
  public LegalDocumentResponse {
    sections = List.copyOf(sections);
  }

  /**
   * Returns the short form, for screens that only link to the text.
   *
   * @return the summary
   */
  public LegalDocumentSummary summary() {
    return new LegalDocumentSummary(id, type, version, languageCode, title, publishedAt);
  }
}
