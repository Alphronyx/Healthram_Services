/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A legal text named on the consents step (1.12): enough to show "I agree to the Terms of Use and
 * Privacy Policy" and to send the version back. The full text comes from {@code GET
 * /v1/legal-documents/{type}/latest} when the patient taps the link.
 *
 * @param id the version id; send it back with the consents
 * @param type {@code terms} or {@code privacy}
 * @param version the version label
 * @param languageCode the language this text is in
 * @param title the title, in that language
 * @param publishedAt when it was published
 */
@Schema(description = "A legal text, without its content")
public record LegalDocumentSummary(
    @Schema(example = "d0000000-0000-4000-8000-000000000001") UUID id,
    @Schema(example = "terms") String type,
    @Schema(example = "1.0") String version,
    @Schema(example = "en") String languageCode,
    @Schema(example = "Terms of Use") String title,
    Instant publishedAt) {}
